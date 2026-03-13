package com.redis.masterclass.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.UUID;

/**
 * TokenService — Concept: String Operations / SETNX / Key Expiry
 *
 * This service demonstrates the core String data type commands used for
 * auth token management, one-time passwords, and session tokens.
 *
 * Key commands:
 *   SET key value EX seconds NX    — set ONLY IF NOT EXISTS, with TTL (atomic SETNX+EXPIRE)
 *   SETEX key seconds value        — set with expiry (deprecated, use SET ... EX)
 *   GET key                        — retrieve value
 *   DEL key                        — delete token (logout)
 *   TTL key                        — remaining TTL in seconds (-1=no TTL, -2=does not exist)
 *   PERSIST key                    — remove TTL (make persistent)
 *   EXPIRE key seconds             — set/reset TTL on existing key
 *   GETDEL key                     — get and delete atomically (one-time use token)
 *
 * Auth token patterns:
 *   Token → userId:  SET token:{uuid}  userId  EX 3600
 *   UserId → token:  SET user:{id}:tok {uuid}  EX 3600
 * Lookup is O(1) in both directions.
 *
 * OTP pattern:
 *   SETNX otp:{userId}  {code}  — only one OTP at a time per user
 *   Short TTL (5 min) via EXPIRE
 *   GETDEL otp:{userId} — consume OTP (atomic read + delete, single use)
 */
@Service
public class TokenService {

    private static final Logger log = LoggerFactory.getLogger(TokenService.class);

    private static final String TOKEN_PREFIX  = "masterclass:token:";
    private static final String USER_TOKEN_PREFIX = "masterclass:user-token:";
    private static final String OTP_PREFIX    = "masterclass:otp:";
    private static final Duration TOKEN_TTL   = Duration.ofHours(1);
    private static final Duration OTP_TTL     = Duration.ofMinutes(5);
    private static final Duration REFRESH_TTL = Duration.ofDays(30);

    private final StringRedisTemplate stringRedisTemplate;

    public TokenService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    // ──────────────────────────────────────────
    // Auth Token Issuance
    // ──────────────────────────────────────────

    /**
     * Issue a new access token for a user.
     * SET masterclass:token:{uuid} userId EX 3600
     * SET masterclass:user-token:{userId} {uuid} EX 3600
     *
     * @return the generated token UUID
     */
    public String issueToken(String userId) {
        String token = UUID.randomUUID().toString();
        // token → userId lookup
        stringRedisTemplate.opsForValue().set(TOKEN_PREFIX + token, userId, TOKEN_TTL);
        // userId → token lookup (for invalidation)
        stringRedisTemplate.opsForValue().set(USER_TOKEN_PREFIX + userId, token, TOKEN_TTL);
        log.info("[TOKEN] Issued token for userId={} ttl={}s", userId, TOKEN_TTL.getSeconds());
        return token;
    }

    /**
     * Issue a long-lived refresh token.
     * SET masterclass:token:refresh:{uuid} userId EX 2592000
     */
    public String issueRefreshToken(String userId) {
        String refreshToken = "refresh_" + UUID.randomUUID().toString();
        stringRedisTemplate.opsForValue().set(TOKEN_PREFIX + refreshToken, userId, REFRESH_TTL);
        return refreshToken;
    }

    // ──────────────────────────────────────────
    // Token Validation
    // ──────────────────────────────────────────

    /**
     * Validate a token and return the userId it belongs to.
     * GET masterclass:token:{token}
     */
    public Optional<String> validateToken(String token) {
        String userId = stringRedisTemplate.opsForValue().get(TOKEN_PREFIX + token);
        return Optional.ofNullable(userId);
    }

    /**
     * Check if a token exists (is not expired).
     */
    public boolean isTokenValid(String token) {
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(TOKEN_PREFIX + token));
    }

    /**
     * Remaining TTL for a token in seconds.
     * TTL masterclass:token:{token}
     * Returns -2 if key doesn't exist, -1 if no expiry.
     */
    public long getTokenTtl(String token) {
        Long ttl = stringRedisTemplate.getExpire(TOKEN_PREFIX + token);
        return ttl != null ? ttl : -2L;
    }

    // ──────────────────────────────────────────
    // Token Revocation
    // ──────────────────────────────────────────

    /**
     * Revoke a specific token (logout from one device).
     * DEL masterclass:token:{token}
     */
    public void revokeToken(String token) {
        // Also remove the userId→token reverse mapping
        Optional<String> userId = validateToken(token);
        stringRedisTemplate.delete(TOKEN_PREFIX + token);
        userId.ifPresent(uid -> {
            String currentToken = stringRedisTemplate.opsForValue().get(USER_TOKEN_PREFIX + uid);
            if (token.equals(currentToken)) {
                stringRedisTemplate.delete(USER_TOKEN_PREFIX + uid);
            }
        });
        log.info("[TOKEN] Revoked token {}", token);
    }

    /**
     * Revoke all tokens for a user (logout from all devices).
     * DEL masterclass:user-token:{userId}  + DEL masterclass:token:{token}
     */
    public void revokeAllForUser(String userId) {
        String token = stringRedisTemplate.opsForValue().get(USER_TOKEN_PREFIX + userId);
        if (token != null) {
            stringRedisTemplate.delete(TOKEN_PREFIX + token);
        }
        stringRedisTemplate.delete(USER_TOKEN_PREFIX + userId);
        log.info("[TOKEN] Revoked all tokens for userId={}", userId);
    }

    /**
     * Extend token TTL (sliding session).
     * EXPIRE masterclass:token:{token} 3600
     */
    public boolean extendToken(String token, Duration extension) {
        boolean extended = Boolean.TRUE.equals(
                stringRedisTemplate.expire(TOKEN_PREFIX + token, extension));
        if (extended) {
            // Also refresh the userId→token key
            Optional<String> userId = validateToken(token);
            userId.ifPresent(uid ->
                    stringRedisTemplate.expire(USER_TOKEN_PREFIX + uid, extension));
        }
        return extended;
    }

    // ──────────────────────────────────────────
    // OTP (One-Time Password)
    // ──────────────────────────────────────────

    /**
     * Generate and store a 6-digit OTP for a user.
     * SETNX masterclass:otp:{userId} {code}
     * Only creates if no OTP already exists (prevents OTP spam).
     *
     * @return the OTP code, or empty if one already exists
     */
    public Optional<String> generateOtp(String userId) {
        String code = String.format("%06d", (int)(Math.random() * 1_000_000));
        String otpKey = OTP_PREFIX + userId;

        // SET NX EX — atomic "only create if missing"
        Boolean created = stringRedisTemplate.opsForValue()
                .setIfAbsent(otpKey, code, OTP_TTL);

        if (Boolean.TRUE.equals(created)) {
            log.info("[OTP] Generated OTP for userId={}", userId);
            return Optional.of(code);
        } else {
            log.warn("[OTP] OTP already active for userId={}", userId);
            return Optional.empty();
        }
    }

    /**
     * Validate and consume an OTP (one-time use).
     * GETDEL masterclass:otp:{userId}
     * Returns true if the provided code matches and wasn't expired.
     */
    public boolean validateAndConsumeOtp(String userId, String providedCode) {
        String otpKey = OTP_PREFIX + userId;
        String storedCode = stringRedisTemplate.opsForValue().getAndDelete(otpKey);
        boolean valid = providedCode != null && providedCode.equals(storedCode);
        log.info("[OTP] OTP validation for userId={} → {}", userId, valid ? "PASS" : "FAIL");
        return valid;
    }

    /**
     * Invalidate an OTP without consuming it (e.g., resend request).
     */
    public void invalidateOtp(String userId) {
        stringRedisTemplate.delete(OTP_PREFIX + userId);
    }
}
