package com.mongodb.model;

/**
 * Review — embedded document inside Product.
 *
 * Demonstrates embedded sub-documents: Review objects are stored
 * INSIDE the product document (no separate collection, no join needed).
 *
 * Best for: small, tightly-coupled child data that is always read with
 * the parent and does not need to be queried independently.
 */
public class Review {

    private String authorEmail;
    private String authorName;
    private int rating;        // 1-5
    private String comment;
    private java.time.LocalDateTime createdAt;

    protected Review() {}

    public Review(String authorEmail, String authorName, int rating, String comment) {
        this.authorEmail = authorEmail;
        this.authorName  = authorName;
        this.rating      = rating;
        this.comment     = comment;
        this.createdAt   = java.time.LocalDateTime.now();
    }

    public String getAuthorEmail()         { return authorEmail; }
    public String getAuthorName()          { return authorName; }
    public int getRating()                 { return rating; }
    public String getComment()             { return comment; }
    public java.time.LocalDateTime getCreatedAt() { return createdAt; }

    public void setRating(int rating)        { this.rating = rating; }
    public void setComment(String comment)   { this.comment = comment; }
}
