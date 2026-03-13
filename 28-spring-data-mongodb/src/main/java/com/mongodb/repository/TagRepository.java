package com.mongodb.repository;

import com.mongodb.model.Tag;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TagRepository extends MongoRepository<Tag, String> {
    Optional<Tag> findBySlug(String slug);
    boolean existsBySlug(String slug);
}
