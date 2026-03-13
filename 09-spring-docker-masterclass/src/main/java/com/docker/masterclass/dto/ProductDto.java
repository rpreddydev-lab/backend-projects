package com.docker.masterclass.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * ProductDto is Serializable so it can be stored in Redis cache.
 * This is essential for Docker container-to-container caching scenarios.
 */
public class ProductDto {

    public static class Request {
        @NotBlank(message = "Product name is required")
        private String name;
        private String description;
        @Positive(message = "Price must be positive")
        private BigDecimal price;
        private Integer stock;

        public Request() {}
        public Request(String name, String description, BigDecimal price, Integer stock) {
            this.name = name; this.description = description;
            this.price = price; this.stock = stock;
        }

        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String name; private String description;
            private BigDecimal price; private Integer stock;
            public Builder name(String n)        { this.name = n; return this; }
            public Builder description(String d) { this.description = d; return this; }
            public Builder price(BigDecimal p)   { this.price = p; return this; }
            public Builder stock(Integer s)      { this.stock = s; return this; }
            public Request build() { return new Request(name, description, price, stock); }
        }

        public String getName()                        { return name; }
        public void setName(String name)               { this.name = name; }
        public String getDescription()                 { return description; }
        public void setDescription(String description) { this.description = description; }
        public BigDecimal getPrice()                   { return price; }
        public void setPrice(BigDecimal price)         { this.price = price; }
        public Integer getStock()                      { return stock; }
        public void setStock(Integer stock)            { this.stock = stock; }
    }

    public static class Response implements Serializable {
        private Long id;
        private String name;
        private String description;
        private BigDecimal price;
        private Integer stock;
        private Boolean active;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        public Response() {}
        public Response(Long id, String name, String description, BigDecimal price,
                        Integer stock, Boolean active, LocalDateTime createdAt, LocalDateTime updatedAt) {
            this.id = id; this.name = name; this.description = description;
            this.price = price; this.stock = stock; this.active = active;
            this.createdAt = createdAt; this.updatedAt = updatedAt;
        }

        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private Long id; private String name; private String description;
            private BigDecimal price; private Integer stock; private Boolean active;
            private LocalDateTime createdAt; private LocalDateTime updatedAt;
            public Builder id(Long id)                    { this.id = id; return this; }
            public Builder name(String n)                 { this.name = n; return this; }
            public Builder description(String d)          { this.description = d; return this; }
            public Builder price(BigDecimal p)            { this.price = p; return this; }
            public Builder stock(Integer s)               { this.stock = s; return this; }
            public Builder active(Boolean a)              { this.active = a; return this; }
            public Builder createdAt(LocalDateTime dt)    { this.createdAt = dt; return this; }
            public Builder updatedAt(LocalDateTime dt)    { this.updatedAt = dt; return this; }
            public Response build() {
                return new Response(id, name, description, price, stock, active, createdAt, updatedAt);
            }
        }

        public Long getId()                            { return id; }
        public void setId(Long id)                     { this.id = id; }
        public String getName()                        { return name; }
        public void setName(String name)               { this.name = name; }
        public String getDescription()                 { return description; }
        public void setDescription(String description) { this.description = description; }
        public BigDecimal getPrice()                   { return price; }
        public void setPrice(BigDecimal price)         { this.price = price; }
        public Integer getStock()                      { return stock; }
        public void setStock(Integer stock)            { this.stock = stock; }
        public Boolean getActive()                     { return active; }
        public void setActive(Boolean active)          { this.active = active; }
        public LocalDateTime getCreatedAt()            { return createdAt; }
        public void setCreatedAt(LocalDateTime t)      { this.createdAt = t; }
        public LocalDateTime getUpdatedAt()            { return updatedAt; }
        public void setUpdatedAt(LocalDateTime t)      { this.updatedAt = t; }
    }
}
