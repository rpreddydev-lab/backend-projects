package com.graphql.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity
@Table(name = "books")
public class Book {

    public enum Genre { FICTION, NON_FICTION, SCIENCE, BIOGRAPHY, TECHNOLOGY, HISTORY }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Genre genre;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private Author author;

    private LocalDate publishedDate;
    private Integer pages;
    private Double rating;

    public Book() {}

    public Book(String title, Genre genre, Author author, LocalDate publishedDate, Integer pages, Double rating) {
        this.title = title;
        this.genre = genre;
        this.author = author;
        this.publishedDate = publishedDate;
        this.pages = pages;
        this.rating = rating;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public Genre getGenre() { return genre; }
    public void setGenre(Genre genre) { this.genre = genre; }
    public Author getAuthor() { return author; }
    public void setAuthor(Author author) { this.author = author; }
    public LocalDate getPublishedDate() { return publishedDate; }
    public void setPublishedDate(LocalDate publishedDate) { this.publishedDate = publishedDate; }
    public Integer getPages() { return pages; }
    public void setPages(Integer pages) { this.pages = pages; }
    public Double getRating() { return rating; }
    public void setRating(Double rating) { this.rating = rating; }
}
