package com.elasticsearch.service;

import com.elasticsearch.document.Product;
import com.elasticsearch.dto.ProductRequest;
import com.elasticsearch.dto.SearchResponse;
import com.elasticsearch.repository.ProductRepository;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregation;
import co.elastic.clients.json.JsonData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.elasticsearch.client.elc.ElasticsearchAggregation;
import org.springframework.data.elasticsearch.client.elc.ElasticsearchAggregations;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.*;
import org.springframework.data.elasticsearch.core.mapping.IndexCoordinates;
import org.springframework.data.elasticsearch.core.query.*;
import org.springframework.data.elasticsearch.core.query.highlight.Highlight;
import org.springframework.data.elasticsearch.core.query.highlight.HighlightField;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Product service demonstrating:
 * <ul>
 *   <li>CRUD via {@link ProductRepository}</li>
 *   <li>Full-text search via {@link ElasticsearchOperations} and {@link NativeQuery}</li>
 *   <li>Multi-match, bool queries, range filters</li>
 *   <li>Aggregations (terms by category)</li>
 *   <li>Pagination and sorting</li>
 *   <li>Highlighting</li>
 *   <li>Bulk indexing</li>
 * </ul>
 */
@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    private static final String INDEX = "products";

    private final ProductRepository    productRepository;
    private final ElasticsearchOperations elasticsearchOperations;

    public ProductService(ProductRepository productRepository,
                          ElasticsearchOperations elasticsearchOperations) {
        this.productRepository    = productRepository;
        this.elasticsearchOperations = elasticsearchOperations;
    }

    // ── CRUD ──────────────────────────────────────────────────────────────

    public Product save(ProductRequest req) {
        Product p = toProduct(UUID.randomUUID().toString(), req);
        return productRepository.save(p);
    }

    public Product update(String id, ProductRequest req) {
        if (!productRepository.existsById(id)) {
            throw new NoSuchElementException("Product not found: " + id);
        }
        Product p = toProduct(id, req);
        return productRepository.save(p);
    }

    public Optional<Product> findById(String id) {
        return productRepository.findById(id);
    }

    public void delete(String id) {
        productRepository.deleteById(id);
    }

    public List<Product> findAll() {
        List<Product> result = new ArrayList<>();
        productRepository.findAll().forEach(result::add);
        return result;
    }

    // ── Repository derived queries ────────────────────────────────────────

    public List<Product> findByCategory(String category) {
        return productRepository.findByCategory(category);
    }

    public List<Product> findByPriceRange(Double min, Double max) {
        return productRepository.findByPriceBetween(min, max);
    }

    public List<Product> findByTag(String tag) {
        return productRepository.findByTagsContaining(tag);
    }

    public List<Product> findAvailable() {
        return productRepository.findByAvailable(true);
    }

    public Page<Product> findAvailablePaged(int page, int size) {
        return productRepository.findByAvailableTrue(
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "rating")));
    }

    // ── Full-text search with NativeQuery ─────────────────────────────────

    /**
     * Multi-match full-text search across name and description.
     * Returns hits with highlighting on the matched fields.
     */
    public SearchResponse<Product> search(String query, int page, int size) {
        org.springframework.data.elasticsearch.core.query.Query esQuery = NativeQuery.builder()
                .withQuery(q -> q.multiMatch(mm -> mm
                        .query(query)
                        .fields("name", "description")
                        .fuzziness("AUTO")
                ))
                .withHighlightQuery(new HighlightQuery(
                        new Highlight(List.of(
                                new HighlightField("name"),
                                new HighlightField("description")
                        )), Product.class))
                .withPageable(PageRequest.of(page, size))
                .build();

        SearchHits<Product> hits = elasticsearchOperations.search(esQuery, Product.class);

        List<Product> products = hits.getSearchHits().stream()
                .map(SearchHit::getContent)
                .collect(Collectors.toList());

        return SearchResponse.of(products, hits.getTotalHits(), page, size, Map.of());
    }

    /**
     * Bool query: must match category + should match keywords in name/description
     * + filter by price range.
     */
    public SearchResponse<Product> advancedSearch(String keyword, String category,
                                                   Double minPrice, Double maxPrice,
                                                   int page, int size) {
        org.springframework.data.elasticsearch.core.query.Query esQuery = NativeQuery.builder()
                .withQuery(q -> q.bool(b -> {
                    if (category != null && !category.isBlank()) {
                        b.must(m -> m.term(t -> t.field("category").value(category)));
                    }
                    if (keyword != null && !keyword.isBlank()) {
                        b.should(s -> s.multiMatch(mm -> mm
                                .query(keyword).fields("name", "description")));
                        b.minimumShouldMatch("1");
                    }
                    if (minPrice != null || maxPrice != null) {
                        b.filter(f -> f.range(r -> {
                            r.field("price");
                            if (minPrice != null) r.gte(JsonData.of(minPrice));
                            if (maxPrice != null) r.lte(JsonData.of(maxPrice));
                            return r;
                        }));
                    }
                    return b;
                }))
                .withPageable(PageRequest.of(page, size))
                .build();

        SearchHits<Product> hits = elasticsearchOperations.search(esQuery, Product.class);
        List<Product> products = hits.getSearchHits().stream()
                .map(SearchHit::getContent)
                .collect(Collectors.toList());

        return SearchResponse.of(products, hits.getTotalHits(), page, size, Map.of());
    }

    /**
     * Terms aggregation: count products per category.
     */
    public Map<String, Long> aggregateByCategory() {
        org.springframework.data.elasticsearch.core.query.Query esQuery = NativeQuery.builder()
                .withQuery(q -> q.matchAll(m -> m))
                .withAggregation("by_category",
                        Aggregation.of(a -> a.terms(t -> t.field("category").size(50))))
                .withMaxResults(0)
                .build();

        SearchHits<Product> hits = elasticsearchOperations.search(esQuery, Product.class);

        Map<String, Long> result = new LinkedHashMap<>();
        AggregationsContainer<?> aggContainer = hits.getAggregations();
        if (aggContainer instanceof ElasticsearchAggregations esAggs) {
            ElasticsearchAggregation byCat = esAggs.get("by_category");
            if (byCat != null) {
                byCat.aggregation().getAggregate().sterms().buckets().array()
                        .forEach(b -> result.put(b.key().stringValue(), b.docCount()));
            }
        }
        return result;
    }

    // ── Bulk indexing ──────────────────────────────────────────────────────

    /**
     * Bulk-indexes a list of products using {@link ElasticsearchOperations#bulkIndex}.
     */
    public void bulkIndex(List<ProductRequest> requests) {
        List<IndexQuery> queries = requests.stream()
                .map(req -> {
                    Product p = toProduct(UUID.randomUUID().toString(), req);
                    return new IndexQueryBuilder()
                            .withId(p.getId())
                            .withObject(p)
                            .build();
                })
                .collect(Collectors.toList());

        elasticsearchOperations.bulkIndex(queries, IndexCoordinates.of(INDEX));
        log.info("Bulk-indexed {} products", queries.size());
    }

    // ── Index management ──────────────────────────────────────────────────

    public void recreateIndex() {
        IndexOperations indexOps = elasticsearchOperations.indexOps(Product.class);
        if (indexOps.exists()) {
            indexOps.delete();
        }
        indexOps.createWithMapping();
        log.info("Recreated index '{}'", INDEX);
    }

    // ── Helpers ───────────────────────────────────────────────────────────

    private Product toProduct(String id, ProductRequest req) {
        return new Product(id, req.name(), req.description(), req.category(),
                req.price(), req.stock(), req.tags(), req.available(),
                req.createdDate(), req.rating());
    }
}
