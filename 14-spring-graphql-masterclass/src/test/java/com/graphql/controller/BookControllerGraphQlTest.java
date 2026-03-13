package com.graphql.controller;

import com.graphql.dto.BookDto.BookFilter;
import com.graphql.dto.ConnectionDto.BookConnection;
import com.graphql.entity.Author;
import com.graphql.entity.Book;
import com.graphql.service.BookService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.GraphQlTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.graphql.test.tester.GraphQlTester;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * @GraphQlTest is a slice test — loads only the GraphQL layer:
 * - Parses schema.graphqls
 * - Wires controllers annotated with @Controller
 * - Does NOT load JPA, datasource, or full Spring context
 * Services must be mocked with @MockBean.
 */
@GraphQlTest(BookController.class)
@Import({com.graphql.config.SubscriptionConfig.class, com.graphql.config.GraphQlConfig.class})
class BookControllerGraphQlTest {

    @Autowired
    private GraphQlTester graphQlTester;

    @MockBean
    private BookService bookService;

    // GraphQlConfig.configureBatchLoaders injects AuthorService — must mock it in slice test
    @MockBean
    private com.graphql.service.AuthorService authorService;

    // ─── books query ──────────────────────────────────────────────────────────

    @Test
    void booksQuery_returnsBookConnection() {
        Author author = new Author("Tolkien", "tolkien@test.com", "Bio");
        author.setId(1L);
        Book book = new Book("The Hobbit", Book.Genre.FICTION, author,
                LocalDate.of(1937, 9, 21), 310, 4.8);
        book.setId(1L);

        BookConnection connection = buildConnection(List.of(book));
        when(bookService.findAll(any(), any(), any())).thenReturn(connection);

        graphQlTester.document("""
                    {
                      books {
                        totalCount
                        edges {
                          cursor
                          node {
                            id
                            title
                            genre
                            rating
                          }
                        }
                        pageInfo {
                          hasNextPage
                          hasPreviousPage
                        }
                      }
                    }
                """)
                .execute()
                .path("books.totalCount").entity(Integer.class).isEqualTo(1)
                .path("books.edges[0].node.title").entity(String.class).isEqualTo("The Hobbit")
                .path("books.edges[0].node.genre").entity(String.class).isEqualTo("FICTION")
                .path("books.pageInfo.hasNextPage").entity(Boolean.class).isEqualTo(false);
    }

    @Test
    void bookQuery_found_returnsBook() {
        Author author = new Author("Tolkien", "tolkien@test.com", "Bio");
        author.setId(1L);
        Book book = new Book("The Hobbit", Book.Genre.FICTION, author,
                LocalDate.of(1937, 9, 21), 310, 4.8);
        book.setId(1L);

        when(bookService.findById(1L)).thenReturn(book);

        graphQlTester.document("""
                    query GetBook($id: ID!) {
                      book(id: $id) {
                        id
                        title
                        pages
                      }
                    }
                """)
                .variable("id", 1)
                .execute()
                .path("book.title").entity(String.class).isEqualTo("The Hobbit")
                .path("book.pages").entity(Integer.class).isEqualTo(310);
    }

    @Test
    void bookQuery_notFound_returnsGraphQlError() {
        when(bookService.findById(99L)).thenThrow(new NoSuchElementException("Book not found: 99"));

        graphQlTester.document("""
                    query {
                      book(id: 99) {
                        title
                      }
                    }
                """)
                .execute()
                .errors()
                .satisfy(errors -> org.assertj.core.api.Assertions.assertThat(errors).isNotEmpty());
    }

    @Test
    void createBookMutation_success() {
        Author author = new Author("Tolkien", "tolkien@test.com", "Bio");
        author.setId(1L);
        Book book = new Book("New Book", Book.Genre.FICTION, author,
                LocalDate.of(2024, 1, 1), 300, 4.0);
        book.setId(10L);

        when(bookService.create(any())).thenReturn(book);

        graphQlTester.document("""
                    mutation CreateBook($input: CreateBookInput!) {
                      createBook(input: $input) {
                        book {
                          id
                          title
                        }
                        errors {
                          message
                          code
                        }
                      }
                    }
                """)
                .variable("input", java.util.Map.of(
                        "title", "New Book",
                        "genre", "FICTION",
                        "authorId", 1,
                        "pages", 300,
                        "rating", 4.0,
                        "publishedDate", "2024-01-01"
                ))
                .execute()
                .path("createBook.book.title").entity(String.class).isEqualTo("New Book")
                .path("createBook.errors").entityList(Object.class).hasSize(0);
    }

    @Test
    void createBookMutation_authorNotFound_returnsError() {
        when(bookService.create(any())).thenThrow(new NoSuchElementException("Author not found: 99"));

        graphQlTester.document("""
                    mutation CreateBook($input: CreateBookInput!) {
                      createBook(input: $input) {
                        book {
                          id
                        }
                        errors {
                          message
                          code
                          field
                        }
                      }
                    }
                """)
                .variable("input", java.util.Map.of(
                        "title", "Ghost Book",
                        "genre", "FICTION",
                        "authorId", 99,
                        "pages", 200,
                        "rating", 3.0,
                        "publishedDate", "2024-01-01"
                ))
                .execute()
                .path("createBook.errors[0].code").entity(String.class).isEqualTo("NOT_FOUND");
    }

    @Test
    void deleteBookMutation_success() {
        when(bookService.delete(5L)).thenReturn(true);

        graphQlTester.document("""
                    mutation {
                      deleteBook(id: 5)
                    }
                """)
                .execute()
                .path("deleteBook").entity(Boolean.class).isEqualTo(true);
    }

    // ─── Helper ───────────────────────────────────────────────────────────────

    private BookConnection buildConnection(List<Book> books) {
        var edges = books.stream()
                .map(b -> new com.graphql.dto.ConnectionDto.BookEdge(
                        b, com.graphql.dto.ConnectionDto.encodeCursor(b.getId())))
                .toList();
        var pageInfo = new com.graphql.dto.ConnectionDto.PageInfo(false, false,
                edges.isEmpty() ? null : edges.getFirst().cursor(),
                edges.isEmpty() ? null : edges.getLast().cursor());
        return new BookConnection(edges, pageInfo, books.size());
    }
}
