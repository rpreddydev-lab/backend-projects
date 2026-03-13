package com.elasticsearch.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.elasticsearch.annotations.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Product document mapped to the {@code products} Elasticsearch index.
 *
 * <p>Demonstrates:
 * <ul>
 *   <li>{@code @Document} — index name, number of shards/replicas</li>
 *   <li>{@code @Field} — field type mapping (TEXT, KEYWORD, DOUBLE, DATE, etc.)</li>
 *   <li>Nested {@code Category} object</li>
 *   <li>Multi-field mapping: {@code name} is searchable as TEXT and sortable as KEYWORD</li>
 * </ul>
 */
@Document(indexName = "products")
@Setting(shards = 1, replicas = 0)
public class Product {

    @Id
    private String id;

    @MultiField(
        mainField = @Field(type = FieldType.Text, analyzer = "standard"),
        otherFields = {
            @InnerField(suffix = "keyword", type = FieldType.Keyword)
        }
    )
    private String name;

    @Field(type = FieldType.Text, analyzer = "standard")
    private String description;

    @Field(type = FieldType.Keyword)
    private String category;

    @Field(type = FieldType.Double)
    private Double price;

    @Field(type = FieldType.Integer)
    private Integer stock;

    @Field(type = FieldType.Keyword)
    private List<String> tags;

    @Field(type = FieldType.Boolean)
    private Boolean available;

    @Field(type = FieldType.Date, format = DateFormat.date)
    private LocalDate createdDate;

    @Field(type = FieldType.Double)
    private Double rating;

    protected Product() {}

    public Product(String id, String name, String description, String category,
                   Double price, Integer stock, List<String> tags,
                   Boolean available, LocalDate createdDate, Double rating) {
        this.id          = id;
        this.name        = name;
        this.description = description;
        this.category    = category;
        this.price       = price;
        this.stock       = stock;
        this.tags        = tags;
        this.available   = available;
        this.createdDate = createdDate;
        this.rating      = rating;
    }

    // ── Getters & Setters ─────────────────────────────────────────────────

    public String      getId()          { return id; }
    public void        setId(String id) { this.id = id; }

    public String      getName()             { return name; }
    public void        setName(String n)     { this.name = n; }

    public String      getDescription()           { return description; }
    public void        setDescription(String d)   { this.description = d; }

    public String      getCategory()              { return category; }
    public void        setCategory(String c)      { this.category = c; }

    public Double      getPrice()                 { return price; }
    public void        setPrice(Double p)         { this.price = p; }

    public Integer     getStock()                 { return stock; }
    public void        setStock(Integer s)        { this.stock = s; }

    public List<String> getTags()                 { return tags; }
    public void         setTags(List<String> t)   { this.tags = t; }

    public Boolean     getAvailable()             { return available; }
    public void        setAvailable(Boolean a)    { this.available = a; }

    public LocalDate   getCreatedDate()           { return createdDate; }
    public void        setCreatedDate(LocalDate d){ this.createdDate = d; }

    public Double      getRating()                { return rating; }
    public void        setRating(Double r)        { this.rating = r; }
}
