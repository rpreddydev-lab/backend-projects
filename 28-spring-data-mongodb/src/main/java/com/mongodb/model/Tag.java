package com.mongodb.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

/**
 * Tag — referenced document (@DBRef) used by Product.
 *
 * Demonstrates @DBRef: Tag is stored in its own "tags" collection and
 * referenced from Product documents (like a foreign key in RDBMS).
 *
 * Trade-off vs embedding:
 *   - @DBRef: normalised, no duplication, requires extra query to resolve
 *   - Embedded: denormalised, single-document read, no join needed
 *
 * Use @DBRef when the referenced data is large, frequently updated, or
 * shared across many documents.
 */
@Document(collection = "tags")
public class Tag {

    @Id
    private String id;

    @Field("name")
    private String name;

    @Field("slug")
    private String slug;      // URL-friendly version e.g. "spring-boot"

    protected Tag() {}

    public Tag(String name, String slug) {
        this.name = name;
        this.slug = slug;
    }

    public String getId()   { return id; }
    public String getName() { return name; }
    public String getSlug() { return slug; }

    public void setName(String name)   { this.name = name; }
    public void setSlug(String slug)   { this.slug = slug; }
}
