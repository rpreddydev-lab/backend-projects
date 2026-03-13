package com.redis.masterclass;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.session.data.redis.config.annotation.web.http.EnableRedisHttpSession;

/**
 * Spring Redis Masterclass
 *
 * Redis concepts covered end-to-end:
 *
 *  1.  Data Structures         — String, Hash, List, Set, ZSet (Sorted Set)
 *  2.  Spring @Cacheable       — @Cacheable / @CachePut / @CacheEvict + TTL
 *  3.  Cache-Aside Pattern     — manual get-or-load with expiry
 *  4.  Write-Through Pattern   — update cache + DB atomically
 *  5.  Redis Streams           — XADD / XREAD / consumer groups (XREADGROUP)
 *  6.  Pub/Sub                 — PUBLISH / MessageListener / ChannelTopic
 *  7.  Distributed Lock        — Redisson RLock (try-lock with timeout + lease)
 *  8.  Rate Limiting           — sliding window counter via Lua script
 *  9.  Session Management      — Spring Session → Redis (HMSET under the hood)
 * 10.  Pipeline / Batch        — executePipelined() for bulk ops without RTT
 * 11.  Lua Scripting           — RedisScript<T> for atomic multi-key ops
 * 12.  Transactions            — MULTI / EXEC via SessionCallback
 * 13.  Sorted Set Leaderboard  — ZADD / ZRANK / ZREVRANGEBYSCORE
 * 14.  HyperLogLog             — PFADD / PFCOUNT for cardinality estimation
 * 15.  Geo Commands            — GEOADD / GEODIST / GEORADIUS
 * 16.  Reactive (Lettuce)      — ReactiveRedisTemplate with Flux/Mono
 * 17.  Key Expiry / TTL        — EXPIRE, PERSIST, TTL, keyspace notifications
 * 18.  Atomic Increment        — INCR / INCRBY for counters
 * 19.  Health Indicator        — custom RedisHealthIndicator
 * 20.  Metrics                 — Micrometer counters/timers via RedisTemplate
 *
 * @see com.redis.masterclass.config.RedisConfig
 * @see com.redis.masterclass.cache.ProductCacheService
 * @see com.redis.masterclass.stream.OrderStreamProducer
 * @see com.redis.masterclass.pubsub.EventPublisher
 * @see com.redis.masterclass.lock.DistributedLockService
 * @see com.redis.masterclass.ratelimit.RateLimiterService
 */
@SpringBootApplication
@EnableCaching
@EnableScheduling
@EnableRedisHttpSession(maxInactiveIntervalInSeconds = 1800,
                        redisNamespace = "masterclass:session")
public class RedisMasterclassApplication {

    public static void main(String[] args) {
        SpringApplication.run(RedisMasterclassApplication.class, args);
    }
}
