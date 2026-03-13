package com.redis.masterclass.controller;

import com.redis.masterclass.dto.ApiResponse;
import com.redis.masterclass.service.LeaderboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * LeaderboardController — Redis Sorted Set operations via REST
 *
 * Demonstrates ZADD / ZINCRBY / ZREVRANK / ZREVRANGE WITHSCORES / ZRANGEBYSCORE / ZCARD
 */
@RestController
@RequestMapping("/api/leaderboard")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @PostMapping("/score")
    public ResponseEntity<ApiResponse<String>> submitScore(
            @RequestParam String playerId,
            @RequestParam double score) {
        leaderboardService.submitScore(playerId, score);
        return ResponseEntity.ok(ApiResponse.ok("Score submitted", "ok"));
    }

    @PostMapping("/score/increment")
    public ResponseEntity<ApiResponse<Double>> addPoints(
            @RequestParam String playerId,
            @RequestParam double points) {
        double newScore = leaderboardService.addPoints(playerId, points);
        return ResponseEntity.ok(ApiResponse.ok(newScore));
    }

    @GetMapping("/top")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getTop(
            @RequestParam(defaultValue = "10") int n) {
        List<Map<String, Object>> top = leaderboardService.getTopN(n);
        return ResponseEntity.ok(ApiResponse.ok(top));
    }

    @GetMapping("/rank/{playerId}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getRank(@PathVariable String playerId) {
        Long rank    = leaderboardService.getRank(playerId);
        Double score = leaderboardService.getScore(playerId);
        if (rank == null) {
            return ResponseEntity.notFound().build();
        }
        Map<String, Object> result = Map.of(
                "playerId", playerId,
                "rank", rank + 1, // 1-based
                "score", score != null ? score : 0.0
        );
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/total")
    public ResponseEntity<ApiResponse<Long>> totalPlayers() {
        return ResponseEntity.ok(ApiResponse.ok(leaderboardService.totalPlayers()));
    }

    @DeleteMapping("/{playerId}")
    public ResponseEntity<ApiResponse<String>> removePlayer(@PathVariable String playerId) {
        leaderboardService.removePlayer(playerId);
        return ResponseEntity.ok(ApiResponse.ok("Player removed", "ok"));
    }

    @DeleteMapping("/reset")
    public ResponseEntity<ApiResponse<String>> reset() {
        leaderboardService.reset();
        return ResponseEntity.ok(ApiResponse.ok("Leaderboard reset", "ok"));
    }
}
