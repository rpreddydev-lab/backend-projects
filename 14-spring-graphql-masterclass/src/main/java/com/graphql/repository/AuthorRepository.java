package com.graphql.repository;

import com.graphql.entity.Author;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AuthorRepository extends JpaRepository<Author, Long> {
    Optional<Author> findByEmail(String email);
    boolean existsByEmail(String email);

    @Query("SELECT a FROM Author a LEFT JOIN FETCH a.books WHERE a.id = :id")
    Optional<Author> findByIdWithBooks(@Param("id") Long id);

    // Batch load for DataLoader — load all authors for a set of IDs in one query
    @Query("SELECT a FROM Author a WHERE a.id IN :ids")
    List<Author> findAllByIdIn(@Param("ids") List<Long> ids);
}
