package com.mongodb.dto;

/**
 * Request DTO for adding a review to a product.
 */
public class AddReviewRequest {

    private String authorEmail;
    private String authorName;
    private int rating;   // 1–5
    private String comment;

    public String getAuthorEmail() { return authorEmail; }
    public String getAuthorName()  { return authorName; }
    public int getRating()         { return rating; }
    public String getComment()     { return comment; }

    public void setAuthorEmail(String e) { this.authorEmail = e; }
    public void setAuthorName(String n)  { this.authorName = n; }
    public void setRating(int r)         { this.rating = r; }
    public void setComment(String c)     { this.comment = c; }
}
