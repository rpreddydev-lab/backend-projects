package com.graphql.controller;

import com.graphql.dto.BookDto.CreateAuthorInput;
import com.graphql.dto.BookDto.UpdateAuthorInput;
import com.graphql.dto.BookDto.UserError;
import com.graphql.entity.Author;
import com.graphql.entity.Book;
import com.graphql.entity.Post;
import com.graphql.service.AuthorService;
import com.graphql.service.BookService;
import com.graphql.service.PostService;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.stereotype.Controller;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Controller
public class AuthorController {

    private final AuthorService authorService;
    private final BookService bookService;
    private final PostService postService;

    public AuthorController(AuthorService authorService,
                            BookService bookService,
                            PostService postService) {
        this.authorService = authorService;
        this.bookService = bookService;
        this.postService = postService;
    }

    // ─── Queries ─────────────────────────────────────────────────────────────

    @QueryMapping
    public List<Author> authors() {
        return authorService.findAll();
    }

    @QueryMapping
    public Author author(@Argument Long id) {
        return authorService.findById(id);
    }

    // ─── Mutations ────────────────────────────────────────────────────────────

    @MutationMapping
    public Map<String, Object> createAuthor(@Argument CreateAuthorInput input) {
        try {
            Author author = authorService.create(input);
            return Map.of("author", author, "errors", List.of());
        } catch (IllegalArgumentException ex) {
            UserError error = new UserError(ex.getMessage(), "DUPLICATE_EMAIL", List.of("email"));
            return Map.of("errors", List.of(error));
        }
    }

    @MutationMapping
    public Map<String, Object> updateAuthor(@Argument Long id, @Argument UpdateAuthorInput input) {
        try {
            Author author = authorService.update(id, input);
            return Map.of("author", author, "errors", List.of());
        } catch (NoSuchElementException ex) {
            UserError error = new UserError(ex.getMessage(), "NOT_FOUND", List.of("id"));
            return Map.of("errors", List.of(error));
        }
    }

    @MutationMapping
    public boolean deleteAuthor(@Argument Long id) {
        return authorService.delete(id);
    }

    // ─── Schema mappings (nested fields) ─────────────────────────────────────

    @SchemaMapping(typeName = "Author", field = "books")
    public List<Book> books(Author author) {
        return bookService.findByAuthorId(author.getId());
    }

    @SchemaMapping(typeName = "Author", field = "posts")
    public List<Post> posts(Author author) {
        return postService.findByAuthorId(author.getId());
    }

    @SchemaMapping(typeName = "Author", field = "bookCount")
    public int bookCount(Author author) {
        return bookService.findByAuthorId(author.getId()).size();
    }
}
