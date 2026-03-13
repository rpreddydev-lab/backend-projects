package com.redis.masterclass.service;

import com.redis.masterclass.BaseIntegrationTest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.ZSetOperations;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.*;

/**
 * LeaderboardServiceTest — Integration tests for Redis Sorted Sets (ZSet)
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class LeaderboardServiceTest extends BaseIntegrationTest {

    @Autowired
    private LeaderboardService leaderboardService;

    @BeforeEach
    void resetLeaderboard() {
        leaderboardService.reset();
    }

    @Test
    @Order(1)
    @DisplayName("submitScore — ZADD adds player with score")
    void testSubmitScore() {
        leaderboardService.submitScore("alice", 1500.0);
        leaderboardService.submitScore("bob",   1200.0);
        leaderboardService.submitScore("carol",  900.0);

        assertThat(leaderboardService.totalPlayers()).isEqualTo(3);
        assertThat(leaderboardService.getScore("alice")).isEqualTo(1500.0);
        assertThat(leaderboardService.getScore("bob")).isEqualTo(1200.0);
    }

    @Test
    @Order(2)
    @DisplayName("getRank — ZREVRANK returns 0-based rank (alice is #1)")
    void testGetRank() {
        leaderboardService.submitScore("alice", 2000.0);
        leaderboardService.submitScore("bob",   1500.0);
        leaderboardService.submitScore("carol",  800.0);

        assertThat(leaderboardService.getRank("alice")).isEqualTo(0L); // rank 1
        assertThat(leaderboardService.getRank("bob")).isEqualTo(1L);   // rank 2
        assertThat(leaderboardService.getRank("carol")).isEqualTo(2L); // rank 3
    }

    @Test
    @Order(3)
    @DisplayName("addPoints — ZINCRBY updates score atomically")
    void testAddPoints() {
        leaderboardService.submitScore("alice", 1000.0);
        double newScore = leaderboardService.addPoints("alice", 500.0);

        assertThat(newScore).isEqualTo(1500.0);
        assertThat(leaderboardService.getScore("alice")).isEqualTo(1500.0);
    }

    @Test
    @Order(4)
    @DisplayName("getTopN — ZREVRANGE returns top players in descending order")
    void testGetTopN() {
        leaderboardService.submitScore("alice", 2000.0);
        leaderboardService.submitScore("bob",   1500.0);
        leaderboardService.submitScore("carol",  900.0);
        leaderboardService.submitScore("dave",   600.0);

        List<Map<String, Object>> top3 = leaderboardService.getTopN(3);

        assertThat(top3).hasSize(3);
        assertThat(top3.get(0).get("playerId")).isEqualTo("alice");
        assertThat(top3.get(1).get("playerId")).isEqualTo("bob");
        assertThat(top3.get(2).get("playerId")).isEqualTo("carol");

        assertThat((Long) top3.get(0).get("rank")).isEqualTo(1L);
        assertThat((Long) top3.get(1).get("rank")).isEqualTo(2L);
    }

    @Test
    @Order(5)
    @DisplayName("removePlayer — ZREM removes member from sorted set")
    void testRemovePlayer() {
        leaderboardService.submitScore("alice", 1000.0);
        leaderboardService.submitScore("bob",   800.0);
        assertThat(leaderboardService.totalPlayers()).isEqualTo(2);

        leaderboardService.removePlayer("alice");
        assertThat(leaderboardService.totalPlayers()).isEqualTo(1);
        assertThat(leaderboardService.getScore("alice")).isNull();
    }

    @Test
    @Order(6)
    @DisplayName("reset — DEL clears the entire leaderboard")
    void testReset() {
        leaderboardService.submitScore("alice", 500.0);
        leaderboardService.submitScore("bob",   300.0);
        assertThat(leaderboardService.totalPlayers()).isGreaterThan(0);

        leaderboardService.reset();
        assertThat(leaderboardService.totalPlayers()).isEqualTo(0);
    }

    @Test
    @Order(7)
    @DisplayName("scoreRange — ZRANGEBYSCORE filters by score range")
    void testScoreRange() {
        leaderboardService.submitScore("alice", 2000.0);
        leaderboardService.submitScore("bob",   1500.0);
        leaderboardService.submitScore("carol",  900.0);
        leaderboardService.submitScore("dave",   400.0);

        Set<ZSetOperations.TypedTuple<Object>> inRange =
                leaderboardService.getByScoreRange(800, 1600);
        // carol (900) and bob (1500) are in [800, 1600]
        assertThat(inRange).hasSize(2);
        Set<String> ids = inRange.stream()
                .map(t -> String.valueOf(t.getValue()))
                .collect(Collectors.toSet());
        assertThat(ids).containsExactlyInAnyOrder("carol", "bob");
    }
}
