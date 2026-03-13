package com.mongodb.controller;

import com.mongodb.model.BlogPost;
import com.mongodb.service.BlogService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * BlogController — REST API demonstrating geospatial and text search queries.
 *
 * Endpoints:
 *   POST  /api/blog                   → create blog post
 *   GET   /api/blog                   → list published (paginated)
 *   GET   /api/blog/{id}              → get by ID + increment view count
 *   GET   /api/blog/search?q=         → full-text search
 *   GET   /api/blog/tag/{tag}         → filter by tag
 *   GET   /api/blog/nearby?lon=&lat=&radiusKm= → geospatial near query
 *   GET   /api/blog/within?lon=&lat=&radiusKm= → geospatial within circle
 */
@RestController
@RequestMapping("/api/blog")
public class BlogController {

    private final BlogService blogService;

    public BlogController(BlogService blogService) {
        this.blogService = blogService;
    }

    @PostMapping
    public ResponseEntity<BlogPost> create(@RequestBody BlogPost post) {
        return ResponseEntity.status(201).body(blogService.create(post));
    }

    @GetMapping
    public Page<BlogPost> listPublished(@PageableDefault(size = 10) Pageable pageable) {
        return blogService.findPublished(pageable);
    }

    @GetMapping("/{id}")
    public ResponseEntity<BlogPost> getById(@PathVariable String id) {
        return blogService.incrementViewCount(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/search")
    public List<BlogPost> textSearch(@RequestParam String q) {
        return blogService.textSearch(q);
    }

    @GetMapping("/tag/{tag}")
    public List<BlogPost> byTag(@PathVariable String tag) {
        return blogService.findByTag(tag);
    }

    /**
     * Geospatial: find posts near a coordinate.
     *
     * Returns each result with its distance from the query point.
     * lon/lat = longitude/latitude (GeoJSON order).
     */
    @GetMapping("/nearby")
    public List<Map<String, Object>> nearby(
            @RequestParam double lon,
            @RequestParam double lat,
            @RequestParam(defaultValue = "10") double radiusKm) {

        GeoResults<BlogPost> results = blogService.findNearby(lon, lat, radiusKm);
        return results.getContent().stream()
                .map(r -> Map.<String, Object>of(
                        "post", r.getContent(),
                        "distanceKm", r.getDistance().getValue()
                ))
                .collect(Collectors.toList());
    }

    @GetMapping("/within")
    public List<BlogPost> within(
            @RequestParam double lon,
            @RequestParam double lat,
            @RequestParam(defaultValue = "10") double radiusKm,
            @RequestParam(defaultValue = "true") boolean publishedOnly) {
        return blogService.findWithinCircle(lon, lat, radiusKm, publishedOnly);
    }
}
