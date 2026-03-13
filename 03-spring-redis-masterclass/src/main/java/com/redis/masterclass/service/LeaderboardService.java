package com.redis.masterclass.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * LeaderboardService — Concept: Redis Sorted Set (ZSet)
 *
 * A sorted set stores members with a floating-point score.
 * Members are sorted by score in ascending order; ties are broken
 * lexicographically. Lookups by rank and score are O(log N).
 *
 * Leaderboard key:  masterclass:leaderboard
 *
 * Commands demonstrated:
 *   ZADD       — add/update member with score         O(log N)
 *   ZSCORE     — get score for a member               O(1)
 *   ZRANK      — get 0-based rank (ascending)         O(log N)
 *   ZREVRANK   — get 0-based rank (descending)        O(log N)
 *   ZRANGE     — range by rank (ascending)            O(log N + M)
 *   ZREVRANGE  — range by rank (descending)           O(log N + M)
 *   ZINCRBY    — increment score atomically           O(log N)
 *   ZCOUNT     — count members in score range         O(log N)
 *   ZCARD      — total member count                   O(1)
 *   ZREM       — remove member                       O(log N)
 *
 * Real-world uses:
 *  - Game leaderboards
 *  - Priority queues (score = priority, ZRANGEBYSCORE for next task)
 *  - Time-ordered events (score = timestamp)
 *  - Rate limiting with sliding window
 */
@Service
public class LeaderboardService {

    private static final Logger log = LoggerFactory.getLogger(LeaderboardService.class);

    private final RedisTemplate<String, Object> redisTemplate;

    @Value("${app.redis.keys.leaderboard:masterclass:leaderboard}")
    private String leaderboardKey;

    public LeaderboardService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * Submit or update a player's score.
     * ZADD masterclass:leaderboard score playerId
     */
    public void submitScore(String playerId, double score) {
        redisTemplate.opsForZSet().add(leaderboardKey, playerId, score);
        log.debug("[LEADERBOARD] ZADD {} {} {}", leaderboardKey, score, playerId);
    }

    /**
     * Atomically add points to existing score.
     * ZINCRBY masterclass:leaderboard delta playerId
     */
    public Double addPoints(String playerId, double delta) {
        return redisTemplate.opsForZSet().incrementScore(leaderboardKey, playerId, delta);
    }

    /**
     * Get player's current score.
     * ZSCORE masterclass:leaderboard playerId
     */
    public Double getScore(String playerId) {
        return redisTemplate.opsForZSet().score(leaderboardKey, playerId);
    }

    /**
     * Get player's rank (0-based, lower = higher score = better rank).
     * ZREVRANK returns position in descending order (rank 0 = highest score).
     */
    public Long getRank(String playerId) {
        return redisTemplate.opsForZSet().reverseRank(leaderboardKey, playerId);
    }

    /**
     * Get top N players with scores (descending).
     * ZREVRANGE masterclass:leaderboard 0 (N-1) WITHSCORES
     */
    public List<Map<String, Object>> getTopN(int n) {
        Set<ZSetOperations.TypedTuple<Object>> results =
                redisTemplate.opsForZSet().reverseRangeWithScores(leaderboardKey, 0, n - 1);

        List<Map<String, Object>> leaderboard = new ArrayList<>();
        if (results == null) return leaderboard;

        long rank = 1;
        for (ZSetOperations.TypedTuple<Object> entry : results) {
            leaderboard.add(Map.of(
                    "rank", rank++,
                    "playerId", String.valueOf(entry.getValue()),
                    "score", entry.getScore()
            ));
        }
        return leaderboard;
    }

    /**
     * Get players within a score range.
     * ZRANGEBYSCORE masterclass:leaderboard min max WITHSCORES
     */
    public Set<ZSetOperations.TypedTuple<Object>> getByScoreRange(double min, double max) {
        return redisTemplate.opsForZSet().rangeByScoreWithScores(leaderboardKey, min, max);
    }

    /**
     * Total number of players.
     * ZCARD masterclass:leaderboard
     */
    public Long totalPlayers() {
        return redisTemplate.opsForZSet().zCard(leaderboardKey);
    }

    /**
     * Remove a player.
     * ZREM masterclass:leaderboard playerId
     */
    public void removePlayer(String playerId) {
        redisTemplate.opsForZSet().remove(leaderboardKey, playerId);
    }

    /**
     * Reset (clear) the leaderboard.
     */
    public void reset() {
        redisTemplate.delete(leaderboardKey);
    }
}
