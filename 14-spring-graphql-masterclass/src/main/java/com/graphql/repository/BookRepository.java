package com.graphql.repository;

import com.graphql.entity.Book;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface BookRepository extends JpaRepository<Book, Long> {

    List<Book> findByAuthorId(Long authorId);

    List<Book> findByGenre(Book.Genre genre);

    @Query("SELECT b FROM Book b WHERE b.rating >= :minRating")
    List<Book> findByMinRating(@Param("minRating") Double minRating);

    @Query("SELECT b FROM Book b WHERE " +
           "(:genre IS NULL OR b.genre = :genre) AND " +
           "(:authorId IS NULL OR b.author.id = :authorId) AND " +
           "(:minRating IS NULL OR b.rating >= :minRating)")
    Page<Book> findWithFilter(
            @Param("genre") Book.Genre genre,
            @Param("authorId") Long authorId,
            @Param("minRating") Double minRating,
            Pageable pageable);

    // Batch load for DataLoader — load books grouped by author ids
    @Query("SELECT b FROM Book b WHERE b.author.id IN :authorIds")
    List<Book> findAllByAuthorIdIn(@Param("authorIds") List<Long> authorIds);
}
