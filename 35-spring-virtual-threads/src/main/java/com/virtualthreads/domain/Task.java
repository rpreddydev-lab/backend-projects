package com.virtualthreads.domain;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Simple Task entity — used to demonstrate virtual-thread JPA operations.
 */
@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(length = 2000)
    private String description;

    @Column(nullable = false)
    private boolean completed = false;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    /** Simulated processing duration in milliseconds (for benchmarking). */
    @Column
    private int processingMs = 0;

    protected Task() {}

    public Task(String title, String description) {
        this.title       = title;
        this.description = description;
    }

    public Long    getId()           { return id; }
    public String  getTitle()        { return title; }
    public void    setTitle(String t){ this.title = t; }
    public String  getDescription()  { return description; }
    public void    setDescription(String d) { this.description = d; }
    public boolean isCompleted()     { return completed; }
    public void    setCompleted(boolean c)  { this.completed = c; }
    public Instant getCreatedAt()    { return createdAt; }
    public int     getProcessingMs() { return processingMs; }
    public void    setProcessingMs(int ms) { this.processingMs = ms; }
}
