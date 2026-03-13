package com.redis.masterclass.model;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * GeoLocation — stored in a Redis Geo set.
 *
 * Key: masterclass:locations
 *
 * Demonstrates:
 *  - GEOADD  — store lat/lon with a member name
 *  - GEODIST — distance between two members
 *  - GEORADIUS / GEOSEARCH — find members within radius
 *  - GEOPOS  — get coordinates of a member
 */
public class GeoLocation implements Serializable {

    private String memberId;
    private String name;
    private double longitude;
    private double latitude;
    private String category;
    private LocalDateTime recordedAt;

    public GeoLocation() {}

    public GeoLocation(String memberId, String name, double longitude, double latitude, String category) {
        this.memberId = memberId;
        this.name = name;
        this.longitude = longitude;
        this.latitude = latitude;
        this.category = category;
        this.recordedAt = LocalDateTime.now();
    }

    public String getMemberId() { return memberId; }
    public void setMemberId(String memberId) { this.memberId = memberId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public LocalDateTime getRecordedAt() { return recordedAt; }
    public void setRecordedAt(LocalDateTime recordedAt) { this.recordedAt = recordedAt; }
}
