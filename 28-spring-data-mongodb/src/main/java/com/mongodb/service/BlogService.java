package com.mongodb.service;

import com.mongodb.model.BlogPost;
import com.mongodb.repository.BlogPostRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.geo.*;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.*;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * BlogService — demonstrates geospatial queries and MongoTemplate text search.
 *
 * Geospatial methods:
 *   findNearby()    — $near query via repository GeoResults
 *   findWithin()    — $geoWithin query via MongoTemplate Circle
 *
 * Coordinates: GeoJSON uses (longitude, latitude) order — the opposite of
 * the common (lat, lon) convention. Spring Data's Point(x, y) = Point(lon, lat).
 */
@Service
public class BlogService {

    private static final Logger log = LoggerFactory.getLogger(BlogService.class);

    private final BlogPostRepository blogPostRepository;
    private final MongoTemplate mongoTemplate;

    public BlogService(BlogPostRepository blogPostRepository,
                       MongoTemplate mongoTemplate) {
        this.blogPostRepository = blogPostRepository;
        this.mongoTemplate = mongoTemplate;
    }

    public BlogPost create(BlogPost post) {
        return blogPostRepository.save(post);
    }

    public Optional<BlogPost> findById(String id) {
        return blogPostRepository.findById(id);
    }

    public Page<BlogPost> findPublished(Pageable pageable) {
        return blogPostRepository.findByPublishedTrue(pageable);
    }

    public List<BlogPost> findByTag(String tag) {
        return blogPostRepository.findByTagsContaining(tag);
    }

    /**
     * Geospatial: find blog posts within {@code radiusKm} km of (lon, lat).
     *
     * Returns GeoResults which wraps each BlogPost with the actual distance.
     * GeoJSON Point order: x = longitude, y = latitude.
     */
    public GeoResults<BlogPost> findNearby(double longitude, double latitude, double radiusKm) {
        Point center = new Point(longitude, latitude);
        Distance distance = new Distance(radiusKm, Metrics.KILOMETERS);
        log.debug("Geospatial near query: center=({},{}) radius={}km", longitude, latitude, radiusKm);
        return blogPostRepository.findByLocationNear(center, distance);
    }

    /**
     * Geospatial: find blog posts within a circle (centre + radius).
     * Uses MongoTemplate for finer control — e.g. adding extra filter criteria.
     */
    public List<BlogPost> findWithinCircle(double longitude, double latitude,
                                           double radiusKm, boolean publishedOnly) {
        Point center = new Point(longitude, latitude);
        Distance distance = new Distance(radiusKm, Metrics.KILOMETERS);
        Circle circle = new Circle(center, distance);

        Criteria geoCriteria = Criteria.where("location").withinSphere(circle);
        Criteria criteria = publishedOnly
                ? new Criteria().andOperator(geoCriteria, Criteria.where("published").is(true))
                : geoCriteria;

        return mongoTemplate.find(new Query(criteria), BlogPost.class);
    }

    /**
     * Full-text search on blog posts (title + content @TextIndexed fields).
     */
    public List<BlogPost> textSearch(String searchTerm) {
        TextCriteria textCriteria = TextCriteria.forDefaultLanguage().matchingAny(searchTerm);
        Query query = TextQuery.queryText(textCriteria).sortByScore();
        return mongoTemplate.find(query, BlogPost.class);
    }

    /**
     * Atomically increment the view count of a blog post.
     * Uses findAndModify to avoid read-then-write race conditions.
     */
    public Optional<BlogPost> incrementViewCount(String id) {
        org.springframework.data.mongodb.core.query.Update update =
                new org.springframework.data.mongodb.core.query.Update().inc("viewCount", 1);
        FindAndModifyOptions options = FindAndModifyOptions.options().returnNew(true);
        BlogPost updated = mongoTemplate.findAndModify(
                new Query(Criteria.where("_id").is(id)), update, options, BlogPost.class);
        return Optional.ofNullable(updated);
    }
}
