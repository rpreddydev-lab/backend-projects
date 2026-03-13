package com.mongodb.repository;

import com.mongodb.model.BlogPost;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.geo.Point;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * BlogPostRepository — demonstrates geospatial query methods.
 *
 * findByLocationNear() uses the 2dsphere index to find documents
 * within a specified distance from a given point.
 *
 * Returns GeoResults<BlogPost> which includes the calculated distance
 * for each result document.
 */
@Repository
public interface BlogPostRepository extends MongoRepository<BlogPost, String> {

    List<BlogPost> findByAuthor(String author);

    Page<BlogPost> findByPublishedTrue(Pageable pageable);

    List<BlogPost> findByTagsContaining(String tag);

    /**
     * Geospatial: find posts within {@code distance} of {@code location}.
     * Spring Data translates this to a $near query with $maxDistance.
     *
     * Returns GeoResults to include calculated distance per document.
     */
    GeoResults<BlogPost> findByLocationNear(Point location, Distance distance);
}
