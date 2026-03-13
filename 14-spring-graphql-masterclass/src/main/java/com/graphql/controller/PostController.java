package com.graphql.controller;

import com.graphql.dto.BookDto.CreatePostInput;
import com.graphql.dto.BookDto.UserError;
import com.graphql.entity.Author;
import com.graphql.entity.Book;
import com.graphql.entity.Comment;
import com.graphql.entity.Post;
import com.graphql.service.PostService;
import org.springframework.graphql.data.method.annotation.Argument;
import org.springframework.graphql.data.method.annotation.MutationMapping;
import org.springframework.graphql.data.method.annotation.QueryMapping;
import org.springframework.graphql.data.method.annotation.SchemaMapping;
import org.springframework.graphql.data.method.annotation.SubscriptionMapping;
import org.springframework.stereotype.Controller;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@Controller
public class PostController {

    private final PostService postService;
    private final Sinks.Many<Book> bookSink;

    public PostController(PostService postService, Sinks.Many<Book> bookSink) {
        this.postService = postService;
        this.bookSink = bookSink;
    }

    // ─── Queries ─────────────────────────────────────────────────────────────

    @QueryMapping
    public List<Post> posts(@Argument Post.Status status) {
        return postService.findByStatus(status);
    }

    @QueryMapping
    public Post post(@Argument Long id) {
        return postService.findById(id);
    }

    // ─── Mutations ────────────────────────────────────────────────────────────

    @MutationMapping
    public Map<String, Object> createPost(@Argument CreatePostInput input) {
        try {
            Post post = postService.create(input);
            return Map.of("post", post, "errors", List.of());
        } catch (NoSuchElementException ex) {
            UserError error = new UserError(ex.getMessage(), "NOT_FOUND", List.of("authorId"));
            return Map.of("errors", List.of(error));
        }
    }

    @MutationMapping
    public Map<String, Object> publishPost(@Argument Long id) {
        try {
            Post post = postService.publish(id);
            return Map.of("post", post, "errors", List.of());
        } catch (NoSuchElementException ex) {
            UserError error = new UserError(ex.getMessage(), "NOT_FOUND", List.of("id"));
            return Map.of("errors", List.of(error));
        } catch (IllegalStateException ex) {
            UserError error = new UserError(ex.getMessage(), "ALREADY_PUBLISHED", List.of("id"));
            return Map.of("errors", List.of(error));
        }
    }

    // ─── Subscriptions ────────────────────────────────────────────────────────

    /**
     * Subscribe to all newly created books.
     * Returns a Flux that emits a Book every time createBook mutation fires.
     */
    @SubscriptionMapping
    public Flux<Book> bookCreated() {
        return bookSink.asFlux();
    }

    /**
     * Subscribe to books created for a specific author.
     */
    @SubscriptionMapping
    public Flux<Book> bookCreatedByAuthor(@Argument Long authorId) {
        return bookSink.asFlux()
                .filter(book -> book.getAuthor() != null
                        && book.getAuthor().getId().equals(authorId));
    }

    // ─── Schema mappings for Post nested fields ──────────────────────────────

    @SchemaMapping(typeName = "Post", field = "author")
    public Author postAuthor(Post post) {
        return post.getAuthor();
    }

    @SchemaMapping(typeName = "Post", field = "comments")
    public List<Comment> comments(Post post) {
        return post.getComments();
    }

    @SchemaMapping(typeName = "Post", field = "commentCount")
    public int commentCount(Post post) {
        return post.getComments().size();
    }

    @SchemaMapping(typeName = "Comment", field = "post")
    public Post commentPost(Comment comment) {
        return comment.getPost();
    }
}
