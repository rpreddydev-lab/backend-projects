package com.redis.masterclass.service;

import com.redis.masterclass.model.GeoLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.geo.Circle;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.geo.Metrics;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * GeoService — Concept: Redis Geo Commands
 *
 * Redis stores geo coordinates internally as a Sorted Set where the score
 * is the geohash of the (longitude, latitude) pair. This gives O(log N)
 * member lookups and efficient radius queries.
 *
 * Commands:
 *   GEOADD   key lon lat member         — store location
 *   GEOPOS   key member                 — get lon/lat
 *   GEODIST  key member1 member2 unit   — distance between two points
 *   GEOSEARCH key FROMMEMBER|FROMLONLAT BYRADIUS|BYBOX [ASC|DESC] COUNT n
 *            — find nearby members (Redis 6.2+ preferred over GEORADIUS)
 *   GEOHASH  key member                 — get base-32 geohash string
 *
 * Precision:
 *   Redis geo encodes coordinates with ~0.6mm precision using 52-bit integers.
 *   Max latitude: ±85.05112878 degrees (Mercator projection limit).
 *
 * Use cases:
 *  - Find nearest stores / delivery drivers / restaurants
 *  - Ride-sharing: match rider to nearby drivers
 *  - Geofencing: detect when a device enters/leaves an area
 */
@Service
public class GeoService {

    private static final Logger log = LoggerFactory.getLogger(GeoService.class);
    private static final String GEO_KEY = "masterclass:locations";

    private final RedisTemplate<String, Object> redisTemplate;

    public GeoService(RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    /**
     * Add a location.
     * GEOADD masterclass:locations lon lat memberId
     */
    public void addLocation(GeoLocation location) {
        redisTemplate.opsForGeo().add(
                GEO_KEY,
                new Point(location.getLongitude(), location.getLatitude()),
                location.getMemberId()
        );
        log.debug("[GEO] GEOADD {} ({},{}) → {}", GEO_KEY,
                location.getLongitude(), location.getLatitude(), location.getMemberId());
    }

    /**
     * Bulk add locations in one command.
     * Returns count of newly added members.
     */
    public Long addLocations(List<GeoLocation> locations) {
        List<RedisGeoCommands.GeoLocation<Object>> geoLocations = locations.stream()
                .map(loc -> new RedisGeoCommands.GeoLocation<Object>(
                        (Object) loc.getMemberId(),
                        new Point(loc.getLongitude(), loc.getLatitude())))
                .toList();
        return redisTemplate.opsForGeo().add(GEO_KEY, geoLocations);
    }

    /**
     * Distance between two members in kilometers.
     * GEODIST masterclass:locations member1 member2 km
     */
    public Double getDistance(String member1, String member2) {
        Distance dist = redisTemplate.opsForGeo().distance(GEO_KEY, member1, member2, Metrics.KILOMETERS);
        return dist != null ? dist.getValue() : null;
    }

    /**
     * Find all members within radiusKm of a given lon/lat.
     */
    public List<java.util.Map<String, Object>> findNearby(
            double longitude, double latitude, double radiusKm) {

        Circle circle = new Circle(
                new Point(longitude, latitude),
                new Distance(radiusKm, Metrics.KILOMETERS));

        RedisGeoCommands.GeoRadiusCommandArgs args = RedisGeoCommands.GeoRadiusCommandArgs
                .newGeoRadiusArgs()
                .includeDistance()
                .includeCoordinates()
                .sortAscending()
                .limit(20);

        GeoResults<RedisGeoCommands.GeoLocation<Object>> results =
                redisTemplate.opsForGeo().radius(GEO_KEY, circle, args);

        if (results == null) return List.of();
        return results.getContent().stream()
                .map(r -> {
                    java.util.Map<String, Object> entry = new java.util.LinkedHashMap<>();
                    entry.put("memberId", r.getContent().getName());
                    entry.put("distanceKm", r.getDistance() != null ? r.getDistance().getValue() : null);
                    Point pt = r.getContent().getPoint();
                    if (pt != null) {
                        entry.put("longitude", pt.getX());
                        entry.put("latitude",  pt.getY());
                    }
                    return entry;
                })
                .toList();
    }

    /**
     * Get coordinates of a member.
     * GEOPOS masterclass:locations member
     */
    public List<Object> getPosition(String... members) {
        List<Point> points = redisTemplate.opsForGeo().position(GEO_KEY, members);
        if (points == null) return List.of();
        return points.stream().map(p -> (Object) p).toList();
    }

    /**
     * Get the geohash string of a member.
     * GEOHASH masterclass:locations member
     */
    public List<String> getGeoHash(String... members) {
        return redisTemplate.opsForGeo().hash(GEO_KEY, members);
    }

    /**
     * Remove a member from the geo set.
     */
    public void removeLocation(String memberId) {
        redisTemplate.opsForGeo().remove(GEO_KEY, memberId);
    }
}
