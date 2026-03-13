package com.mongodb.model;

import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexType;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexed;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.index.TextIndexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.geo.Point;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * BlogPost — demonstrates geospatial indexing and queries.
 *
 * @GeoSpatialIndexed(type = GeoSpatialIndexType.GEO_2DSPHERE)
 *   Creates a 2dsphere index on the "location" field.
 *   Enables: near(), within(Circle), within(Box), within(Polygon)
 *
 * Spring Data geo types:
 *   Point     — (longitude, latitude) — NOTE: longitude first!
 *   Distance  — with Metrics.KILOMETERS or Metrics.MILES
 *   Circle    — center Point + radius Distance
 *
 * Example queries:
 *   blogPostRepository.findByLocationNear(new Point(lon, lat), new Distance(5, KILOMETERS))
 *   mongoTemplate.query(BlogPost.class).near(new NearQuery(...))
 */
@Document(collection = "blog_posts")
public class BlogPost {

    @Id
    private String id;

    @TextIndexed(weight = 3)
    @Field("title")
    private String title;

    @TextIndexed
    @Field("content")
    private String content;

    @Indexed
    @Field("author")
    private String author;

    @Field("tags")
    private List<String> tags = new ArrayList<>();

    /**
     * GeoJSON Point: stores [longitude, latitude].
     * The 2dsphere index enables spherical geometry (accurate Earth-radius calcs).
     */
    @GeoSpatialIndexed(type = GeoSpatialIndexType.GEO_2DSPHERE)
    @Field("location")
    private Point location;

    @Field("cityName")
    private String cityName;

    @Field("published")
    private boolean published;

    @Field("viewCount")
    private long viewCount;

    @CreatedDate
    @Field("createdAt")
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Field("updatedAt")
    private LocalDateTime updatedAt;

    protected BlogPost() {}

    public BlogPost(String title, String content, String author,
                    Point location, String cityName) {
        this.title = title;
        this.content = content;
        this.author = author;
        this.location = location;
        this.cityName = cityName;
        this.published = true;
        this.viewCount = 0;
    }

    // Getters
    public String getId()               { return id; }
    public String getTitle()            { return title; }
    public String getContent()          { return content; }
    public String getAuthor()           { return author; }
    public List<String> getTags()       { return tags; }
    public Point getLocation()          { return location; }
    public String getCityName()         { return cityName; }
    public boolean isPublished()        { return published; }
    public long getViewCount()          { return viewCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public void setTitle(String title)         { this.title = title; }
    public void setContent(String content)     { this.content = content; }
    public void setTags(List<String> tags)     { this.tags = tags; }
    public void setPublished(boolean published){ this.published = published; }
    public void incrementViewCount()           { this.viewCount++; }
}
