package com.mongodb.model;

/**
 * Category — embedded value object inside Product.
 *
 * Unlike @DBRef (Tag), Category is denormalised into every Product document.
 * This avoids a second DB round-trip when loading a product list.
 *
 * If categories change name, you'd need to run an update query on all
 * products — the classic embedded-vs-referenced trade-off.
 */
public class Category {

    private String name;
    private String code;    // unique code e.g. "ELECTRONICS", "BOOKS"

    protected Category() {}

    public Category(String name, String code) {
        this.name = name;
        this.code = code;
    }

    public String getName() { return name; }
    public String getCode() { return code; }

    public void setName(String name) { this.name = name; }
    public void setCode(String code) { this.code = code; }
}
