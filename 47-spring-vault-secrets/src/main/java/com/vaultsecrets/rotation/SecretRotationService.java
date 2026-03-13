package com.vaultsecrets.rotation;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Demonstrates the secret rotation concept.
 *
 * <p>In production, a scheduled job would:
 * <ol>
 *   <li>Call Vault / AWS Secrets Manager to renew the lease or rotate the secret.</li>
 *   <li>Update the in-memory secret reference atomically.</li>
 *   <li>Optionally signal downstream beans to reconnect (e.g., DataSource refresh).</li>
 * </ol>
 *
 * Here we simulate rotation by generating a new random token on a schedule.</p>
 */
@Service
@Slf4j
public class SecretRotationService {

    /** Current active secret (simulated). */
    private volatile String currentSecret = UUID.randomUUID().toString();
    private volatile Instant lastRotatedAt = Instant.now();
    private final AtomicInteger rotationCount = new AtomicInteger(0);

    /**
     * Returns the current active secret version info.
     */
    public Map<String, Object> getSecretStatus() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("currentSecretMasked",  mask(currentSecret));
        m.put("lastRotatedAt",        lastRotatedAt.toString());
        m.put("rotationCount",        rotationCount.get());
        m.put("explanation",
              "In production, use Vault dynamic secrets or AWS Secrets Manager automatic rotation. " +
              "The application fetches the current value from Vault on each use, or caches with a TTL.");
        return m;
    }

    /**
     * Manually trigger rotation (REST-callable).
     */
    public Map<String, Object> rotateNow() {
        String old = currentSecret;
        currentSecret = UUID.randomUUID().toString();
        lastRotatedAt = Instant.now();
        int count = rotationCount.incrementAndGet();
        log.info("Secret rotated (#{}) — old: {} new: {}", count, mask(old), mask(currentSecret));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rotated",         true);
        m.put("rotationNumber",  count);
        m.put("newSecretMasked", mask(currentSecret));
        m.put("rotatedAt",       lastRotatedAt.toString());
        return m;
    }

    /**
     * Scheduled rotation every 60 seconds (simulating Vault lease renewal TTL).
     * In production, align this with Vault lease_duration.
     */
    @Scheduled(fixedRateString = "${app.secret-rotation.interval-ms:60000}")
    public void scheduledRotation() {
        rotateNow();
        log.debug("Scheduled secret rotation complete");
    }

    private String mask(String secret) {
        if (secret == null || secret.length() < 8) return "****";
        return secret.substring(0, 4) + "****" + secret.substring(secret.length() - 4);
    }
}
