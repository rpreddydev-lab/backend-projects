package com.redis.masterclass.controller;

import com.redis.masterclass.dto.ApiResponse;
import com.redis.masterclass.model.GeoLocation;
import com.redis.masterclass.service.GeoService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * GeoController — Redis Geo commands via REST
 *
 * Demonstrates GEOADD / GEODIST / GEORADIUS / GEOPOS / GEOHASH
 */
@RestController
@RequestMapping("/api/geo")
public class GeoController {

    private final GeoService geoService;

    public GeoController(GeoService geoService) {
        this.geoService = geoService;
    }

    @PostMapping("/location")
    public ResponseEntity<ApiResponse<String>> addLocation(@RequestBody GeoLocation location) {
        geoService.addLocation(location);
        return ResponseEntity.ok(ApiResponse.ok("Location added", "ok"));
    }

    @PostMapping("/locations")
    public ResponseEntity<ApiResponse<Long>> addLocations(@RequestBody List<GeoLocation> locations) {
        Long count = geoService.addLocations(locations);
        return ResponseEntity.ok(ApiResponse.ok(count));
    }

    @GetMapping("/distance")
    public ResponseEntity<ApiResponse<Map<String, Object>>> distance(
            @RequestParam String from,
            @RequestParam String to) {
        Double dist = geoService.getDistance(from, to);
        if (dist == null) {
            return ResponseEntity.ok(ApiResponse.error("One or both locations not found"));
        }
        return ResponseEntity.ok(ApiResponse.ok(Map.of("from", from, "to", to, "distanceKm", dist)));
    }

    @GetMapping("/nearby")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> nearby(
            @RequestParam double longitude,
            @RequestParam double latitude,
            @RequestParam(defaultValue = "10") double radiusKm) {
        List<Map<String, Object>> results = geoService.findNearby(longitude, latitude, radiusKm);
        return ResponseEntity.ok(ApiResponse.ok(results));
    }

    @GetMapping("/position/{memberId}")
    public ResponseEntity<ApiResponse<List<Object>>> position(@PathVariable String memberId) {
        List<Object> positions = geoService.getPosition(memberId);
        return ResponseEntity.ok(ApiResponse.ok(positions));
    }

    @GetMapping("/hash/{memberId}")
    public ResponseEntity<ApiResponse<List<String>>> geoHash(@PathVariable String memberId) {
        List<String> hashes = geoService.getGeoHash(memberId);
        return ResponseEntity.ok(ApiResponse.ok(hashes));
    }

    @DeleteMapping("/{memberId}")
    public ResponseEntity<ApiResponse<String>> remove(@PathVariable String memberId) {
        geoService.removeLocation(memberId);
        return ResponseEntity.ok(ApiResponse.ok("Location removed", "ok"));
    }
}
