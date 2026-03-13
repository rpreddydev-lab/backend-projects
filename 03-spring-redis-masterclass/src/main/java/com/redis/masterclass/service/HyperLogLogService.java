package com.redis.masterclass.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * HyperLogLogService — Concept: HyperLogLog (Probabilistic Cardinality)
 *
 * HyperLogLog (HLL) estimates the cardinality (unique count) of a set using
 * a fixed amount of memory (~12 KB) regardless of the number of distinct elements.
 *
 * Trade-off:
 *  - Exact count: O(N) memory.
 *  - HLL:         O(1) memory, ~0.81% standard error.
 *
 * Commands:
 *   PFADD   key element [element ...]   — add elements to the HLL
 *   PFCOUNT key [key ...]               — count distinct elements
 *   PFMERGE dest key [key ...]          — merge HLLs (union cardinality)
 *
 * Use cases:
 *  - Count unique page visitors per day/week/month
 *  - Count unique search queries
 *  - Count distinct IPs accessing an endpoint
 *  - A/B test unique user counts
 *
 * Keys used:
 *   masterclass:pageviews:<date>        — unique visitors today
 *   masterclass:pageviews:week          — merged weekly unique visitors
 */
@Service
public class HyperLogLogService {

    private static final Logger log = LoggerFactory.getLogger(HyperLogLogService.class);

    private final StringRedisTemplate stringRedisTemplate;

    @Value("${app.redis.keys.page-views:masterclass:pageviews}")
    private String pageViewsKey;

    public HyperLogLogService(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * Record a page view from a user (by userId or sessionId).
     * PFADD masterclass:pageviews:<date> <userId>
     * Returns true if the cardinality estimate changed (i.e., new unique visitor).
     */
    public boolean recordPageView(String date, String userId) {
        String key = pageViewsKey + ":" + date;
        Long result = stringRedisTemplate.opsForHyperLogLog().add(key, userId);
        log.debug("[HLL] PFADD {} {} → changed={}", key, userId, result);
        return Long.valueOf(1L).equals(result);
    }

    /**
     * Count unique visitors for a specific date.
     * PFCOUNT masterclass:pageviews:<date>
     */
    public long countUniqueVisitors(String date) {
        return stringRedisTemplate.opsForHyperLogLog()
                .size(pageViewsKey + ":" + date);
    }

    /**
     * Count unique visitors across multiple dates (union cardinality).
     * PFCOUNT key1 key2 ... (Redis merges them virtually without mutation)
     */
    public long countUniqueVisitorsRange(List<String> dates) {
        String[] keys = dates.stream()
                .map(d -> pageViewsKey + ":" + d)
                .toArray(String[]::new);
        return stringRedisTemplate.opsForHyperLogLog().size(keys);
    }

    /**
     * Merge daily HLLs into a weekly HLL for persistent weekly view.
     * PFMERGE masterclass:pageviews:week day1 day2 ... day7
     */
    public void mergeIntoWeekly(String weekKey, List<String> dayKeys) {
        String destKey = pageViewsKey + ":" + weekKey;
        String[] sourceKeys = dayKeys.stream()
                .map(d -> pageViewsKey + ":" + d)
                .toArray(String[]::new);
        stringRedisTemplate.opsForHyperLogLog().union(destKey, sourceKeys);
        log.debug("[HLL] PFMERGE {} ← {} keys", destKey, sourceKeys.length);
    }
}
