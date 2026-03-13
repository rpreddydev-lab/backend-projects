package com.mongodb;

import com.mongodb.config.MongoConverterConfig;
import com.mongodb.model.BlogPost;
import com.mongodb.repository.BlogPostRepository;
import com.mongodb.service.BlogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.geo.Point;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * GeospatialTest — verifies 2dsphere geospatial queries.
 *
 * Test coordinates (approximate city centres, GeoJSON order: longitude, latitude):
 *   New York City:  lon=-73.9857, lat=40.7484
 *   Central Park:   lon=-73.9654, lat=40.7829  (~4.5 km from NYC centre)
 *   Boston:         lon=-71.0589, lat=42.3601  (~306 km from NYC)
 *   Los Angeles:    lon=-118.2437, lat=34.0522 (~3940 km from NYC)
 *
 * GeoSpatial index note: the 2dsphere index is created automatically
 * because auto-index-creation=true is in application properties.
 *
 * Important: GeoJSON stores coordinates as [longitude, latitude].
 * Spring Data's Point(x, y) = Point(longitude, latitude).
 */
@DataMongoTest
@Testcontainers
@Import({MongoConverterConfig.class, BlogService.class})
class GeospatialTest {

    @Container
    static MongoDBContainer mongoDBContainer = new MongoDBContainer(
            DockerImageName.parse("mongo:7.0"));

    @DynamicPropertySource
    static void mongoProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.uri", mongoDBContainer::getReplicaSetUrl);
        registry.add("spring.data.mongodb.auto-index-creation", () -> "true");
    }

    @Autowired BlogService blogService;
    @Autowired BlogPostRepository blogPostRepository;

    // GeoJSON: [longitude, latitude]
    static final Point NYC         = new Point(-73.9857,  40.7484);
    static final Point CENTRAL_PARK= new Point(-73.9654,  40.7829);
    static final Point BOSTON      = new Point(-71.0589,  42.3601);
    static final Point LOS_ANGELES = new Point(-118.2437, 34.0522);

    @BeforeEach
    void setUp() {
        blogPostRepository.deleteAll();

        // Note: 2dsphere index is created automatically by auto-index-creation=true
        // (configured via @GeoSpatialIndexed on BlogPost.location)

        blogService.create(new BlogPost("NYC Tech Meetup",    "JavaScript event in Manhattan", "alice", NYC,          "New York"));
        blogService.create(new BlogPost("Central Park Run",   "Weekend running group",         "bob",   CENTRAL_PARK, "New York"));
        blogService.create(new BlogPost("Boston Spring Talk", "Spring Boot conference",        "carol", BOSTON,       "Boston"));
        blogService.create(new BlogPost("LA Hackathon",       "West coast coding event",       "dave",  LOS_ANGELES,  "Los Angeles"));
    }

    // ─── findByLocationNear (repository) ──────────────────────────────────────

    @Test
    void findNearby_within10km_returnsNYCPosts() {
        GeoResults<BlogPost> results = blogService.findNearby(
                NYC.getX(), NYC.getY(), 10.0);

        assertThat(results.getContent()).isNotEmpty();
        // NYC and Central Park (~4.5km) should be within 10km
        List<String> cities = results.getContent().stream()
                .map(r -> r.getContent().getCityName())
                .toList();
        assertThat(cities).contains("New York");
    }

    @Test
    void findNearby_within1km_returnsOnlyNearestPost() {
        // Only the NYC post itself should be within 1km of NYC centre
        GeoResults<BlogPost> results = blogService.findNearby(
                NYC.getX(), NYC.getY(), 1.0);

        assertThat(results.getContent()).hasSize(1);
        assertThat(results.getContent().get(0).getContent().getCityName()).isEqualTo("New York");
    }

    @Test
    void findNearby_distanceIsPopulatedInResults() {
        GeoResults<BlogPost> results = blogService.findNearby(
                NYC.getX(), NYC.getY(), 10.0);

        for (GeoResult<BlogPost> result : results) {
            assertThat(result.getDistance().getValue()).isGreaterThanOrEqualTo(0.0);
        }
    }

    @Test
    void findNearby_farAwayCities_notReturned() {
        GeoResults<BlogPost> results = blogService.findNearby(
                NYC.getX(), NYC.getY(), 50.0);

        List<String> cities = results.getContent().stream()
                .map(r -> r.getContent().getCityName())
                .toList();
        assertThat(cities).doesNotContain("Los Angeles");
    }

    // ─── findWithinCircle (MongoTemplate) ────────────────────────────────────

    @Test
    void findWithinCircle_returnsPostsInsideRadius() {
        List<BlogPost> posts = blogService.findWithinCircle(
                NYC.getX(), NYC.getY(), 10.0, false);

        assertThat(posts).isNotEmpty();
        assertThat(posts).extracting(BlogPost::getCityName)
                .contains("New York");
    }

    @Test
    void findWithinCircle_excludesDistantPosts() {
        List<BlogPost> posts = blogService.findWithinCircle(
                NYC.getX(), NYC.getY(), 100.0, false);

        assertThat(posts).extracting(BlogPost::getCityName)
                .doesNotContain("Los Angeles");
    }

    // ─── incrementViewCount (findAndModify) ──────────────────────────────────

    @Test
    void incrementViewCount_atomicallyIncrementsCounter() {
        BlogPost post = blogPostRepository.findAll().get(0);
        long initial = post.getViewCount();

        Optional<BlogPost> updated = blogService.incrementViewCount(post.getId());

        assertThat(updated).isPresent();
        assertThat(updated.get().getViewCount()).isEqualTo(initial + 1);
    }

    @Test
    void incrementViewCount_returnsEmpty_forUnknownId() {
        Optional<BlogPost> result = blogService.incrementViewCount("nonexistent-id");
        assertThat(result).isEmpty();
    }
}
