package com.redis.masterclass.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Set;

/**
 * OnlineUsersService — Concept: Redis Sets (SADD / SMEMBERS / SCARD / SUNION / SINTERSTORE)
 *
 * Sets store unique, unordered string members — perfect for tracking online users,
 * tags, group memberships, or any "unique collection" problem.
 *
 * Key commands:
 *   SADD key m1 m2 …          — add members (returns count of NEW adds)
 *   SREM key m1 m2 …          — remove members
 *   SCARD key                 — count (cardinality)
 *   SISMEMBER key m           — test membership O(1)
 *   SMEMBERS key              — return all members (avoid on large sets)
 *   SUNION k1 k2 …            — union of all given sets
 *   SINTER k1 k2 …            — intersection (members in ALL sets)
 *   SDIFF k1 k2 …             — difference (in k1 but not k2)
 *   SUNIONSTORE dest k1 k2 …  — SUNION and save result in dest
 *   SINTERSTORE dest k1 k2 …  — SINTER and save result in dest
 *   SRANDMEMBER key count     — random members (sampling)
 *   SPOP key count            — random pop
 *
 * Why not just use a List?
 *   Sets guarantee uniqueness (O(1) lookup), Lists do not.
 *
 * Online presence pattern:
 *   SADD   masterclass:online   userId  — user connects
 *   SREM   masterclass:online   userId  — user disconnects
 *   SCARD  masterclass:online           — how many online right now?
 *
 * Friends / mutual connections:
 *   SINTER masterclass:friends:alice masterclass:friends:bob → common friends
 */
@Service
public class OnlineUsersService {

    private static final Logger log = LoggerFactory.getLogger(OnlineUsersService.class);

    private static final String ONLINE_KEY   = "masterclass:online";
    private static final String FRIENDS_PREFIX = "masterclass:friends:";
    private static final String ROOM_PREFIX    = "masterclass:room:";

    private final StringRedisTemplate stringRedisTemplate;

    public OnlineUsersService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    // ──────────────────────────────────────────
    // Online presence
    // ──────────────────────────────────────────

    /**
     * Mark user as online.
     * SADD masterclass:online userId
     * Returns true if the user was newly added (was offline).
     */
    public boolean userOnline(String userId) {
        Long added = stringRedisTemplate.opsForSet().add(ONLINE_KEY, userId);
        log.debug("[SET] SADD {} {} → {}", ONLINE_KEY, userId, added);
        return added != null && added > 0;
    }

    /**
     * Mark user as offline.
     * SREM masterclass:online userId
     */
    public boolean userOffline(String userId) {
        Long removed = stringRedisTemplate.opsForSet().remove(ONLINE_KEY, (Object) userId);
        return removed != null && removed > 0;
    }

    /**
     * Check if a user is currently online.
     * SISMEMBER masterclass:online userId
     */
    public boolean isOnline(String userId) {
        return Boolean.TRUE.equals(stringRedisTemplate.opsForSet().isMember(ONLINE_KEY, userId));
    }

    /**
     * Count of all online users.
     * SCARD masterclass:online
     */
    public long onlineCount() {
        Long count = stringRedisTemplate.opsForSet().size(ONLINE_KEY);
        return count != null ? count : 0L;
    }

    /**
     * Get all online user IDs.
     * SMEMBERS masterclass:online  (use with care on large sets)
     */
    public Set<String> getAllOnline() {
        return stringRedisTemplate.opsForSet().members(ONLINE_KEY);
    }

    // ──────────────────────────────────────────
    // Room membership
    // ──────────────────────────────────────────

    /**
     * Join a chat room.
     * SADD masterclass:room:<roomId> userId
     */
    public void joinRoom(String roomId, String userId) {
        stringRedisTemplate.opsForSet().add(ROOM_PREFIX + roomId, userId);
        stringRedisTemplate.expire(ROOM_PREFIX + roomId, Duration.ofHours(24));
    }

    public void leaveRoom(String roomId, String userId) {
        stringRedisTemplate.opsForSet().remove(ROOM_PREFIX + roomId, (Object) userId);
    }

    public Set<String> roomMembers(String roomId) {
        return stringRedisTemplate.opsForSet().members(ROOM_PREFIX + roomId);
    }

    public long roomSize(String roomId) {
        Long size = stringRedisTemplate.opsForSet().size(ROOM_PREFIX + roomId);
        return size != null ? size : 0L;
    }

    // ──────────────────────────────────────────
    // Friends / Social Graph
    // ──────────────────────────────────────────

    /**
     * Add friends to a user's friend list.
     * SADD masterclass:friends:<userId> friendId …
     */
    public void addFriend(String userId, String friendId) {
        stringRedisTemplate.opsForSet().add(FRIENDS_PREFIX + userId, friendId);
        stringRedisTemplate.opsForSet().add(FRIENDS_PREFIX + friendId, userId); // bidirectional
    }

    public void removeFriend(String userId, String friendId) {
        stringRedisTemplate.opsForSet().remove(FRIENDS_PREFIX + userId, (Object) friendId);
        stringRedisTemplate.opsForSet().remove(FRIENDS_PREFIX + friendId, (Object) userId);
    }

    /**
     * Mutual friends between two users.
     * SINTER masterclass:friends:alice masterclass:friends:bob
     */
    public Set<String> mutualFriends(String userA, String userB) {
        return stringRedisTemplate.opsForSet()
                .intersect(FRIENDS_PREFIX + userA, FRIENDS_PREFIX + userB);
    }

    /**
     * All friends from both users combined (union).
     * SUNION masterclass:friends:alice masterclass:friends:bob
     */
    public Set<String> allFriends(String userA, String userB) {
        return stringRedisTemplate.opsForSet()
                .union(FRIENDS_PREFIX + userA, FRIENDS_PREFIX + userB);
    }

    /**
     * Friends of userA who are NOT friends of userB ("friend suggestions").
     * SDIFF masterclass:friends:alice masterclass:friends:bob
     */
    public Set<String> friendSuggestions(String userId, String targetUserId) {
        return stringRedisTemplate.opsForSet()
                .difference(FRIENDS_PREFIX + userId, FRIENDS_PREFIX + targetUserId);
    }

    public Set<String> getFriends(String userId) {
        return stringRedisTemplate.opsForSet().members(FRIENDS_PREFIX + userId);
    }

    /**
     * Which of a user's friends are currently online?
     * SINTERSTORE result masterclass:online masterclass:friends:alice
     * Returns members in BOTH sets.
     */
    public Set<String> onlineFriends(String userId) {
        return stringRedisTemplate.opsForSet()
                .intersect(ONLINE_KEY, FRIENDS_PREFIX + userId);
    }
}
