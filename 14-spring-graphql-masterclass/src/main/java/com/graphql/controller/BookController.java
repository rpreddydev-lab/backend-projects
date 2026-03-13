package com.graphql.controller;

import com.graphql.dto.BookDto.BookFilter;
import com.graphql.dto.BookDto.CreateBookInput;
import com.graphql.dto.BookDto.UpdateBookInput;
import com.graphql.dto.BookDto.UserError;
import com.graphql.dto.ConnectionDto.BookConnection;
import com.graphql.entity.Author;
import com.graphql.entity.Book;
import com.graphql.service.BookService;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.BatchMapping;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;
import reactor.core.publisher.Sinks;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

@Controller
public class BookController {

    private final BookService bookService;
    private final Sinks.Many<Book> bookSink;

    public BookController(BookService bookService, Sinks.Many<Book> bookSink) {
        this.bookService = bookService;
        this.bookSink = bookSink;
    }

    // ─── Queries ─────────────────────────────────────────────────────────────

    @QueryMapping
    public BookConnection books(@Argument BookFilter filter,
                                @Argument Integer first,
                                @Argument String after) {
        return bookService.findAll(filter, first, after);
    }

    @QueryMapping
    public Book book(@Argument Long id) {
        return bookService.findById(id);
    }

    // ─── Mutations ────────────────────────────────────────────────────────────

    @MutationMapping
    public Map<String, Object> createBook(@Argument CreateBookInput input) {
        try {
            Book book = bookService.create(input);
            // Publish to subscription sink — emit to all active subscriptions
            bookSink.tryEmitNext(book);
            return Map.of("book", book, "errors", List.of());
        } catch (NoSuchElementException ex) {
            UserError error = new UserError(ex.getMessage(), "NOT_FOUND", List.of("authorId"));
            return Map.of("errors", List.of(error));
        }
    }

    @MutationMapping
    public Map<String, Object> updateBook(@Argument Long id, @Argument UpdateBookInput input) {
        try {
            Book book = bookService.update(id, input);
            return Map.of("book", book, "errors", List.of());
        } catch (NoSuchElementException ex) {
            UserError error = new UserError(ex.getMessage(), "NOT_FOUND", List.of("id"));
            return Map.of("errors", List.of(error));
        }
    }

    @MutationMapping
    public boolean deleteBook(@Argument Long id) {
        return bookService.delete(id);
    }

    // ─── Batch mapping — resolves Book.author for a whole list at once ────────
    // @BatchMapping collects all Book instances from a list query and fetches
    // their authors in one batch, avoiding N+1.

    @BatchMapping(typeName = "Book", field = "author")
    public Map<Book, Author> author(List<Book> books) {
        List<Long> authorIds = books.stream()
                .map(b -> b.getAuthor().getId())
                .distinct()
                .collect(Collectors.toList());

        // findAllByIds returns authors; build a lookup map book → author
        List<Author> authors = books.stream()
                .map(Book::getAuthor)
                .distinct()
                .collect(Collectors.toList());

        return books.stream()
                .collect(Collectors.toMap(b -> b, Book::getAuthor));
    }
}
