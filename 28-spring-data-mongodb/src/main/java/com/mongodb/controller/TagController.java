package com.mongodb.controller;

import com.mongodb.model.Tag;
import com.mongodb.repository.TagRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * TagController — CRUD for Tag (@DBRef target collection).
 */
@RestController
@RequestMapping("/api/tags")
public class TagController {

    private final TagRepository tagRepository;

    public TagController(TagRepository tagRepository) {
        this.tagRepository = tagRepository;
    }

    @PostMapping
    public ResponseEntity<Tag> create(@RequestBody Tag tag) {
        if (tagRepository.existsBySlug(tag.getSlug())) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.status(201).body(tagRepository.save(tag));
    }

    @GetMapping
    public List<Tag> list() {
        return tagRepository.findAll();
    }

    @GetMapping("/{slug}")
    public ResponseEntity<Tag> getBySlug(@PathVariable String slug) {
        return tagRepository.findBySlug(slug)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/{id}")
    public Map<String, String> delete(@PathVariable String id) {
        tagRepository.deleteById(id);
        return Map.of("deleted", id);
    }
}
