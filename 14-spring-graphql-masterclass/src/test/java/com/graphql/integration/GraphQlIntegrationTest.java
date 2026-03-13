package com.graphql.integration;

import com.graphql.entity.Author;
import com.graphql.entity.Book;
import com.graphql.repository.AuthorRepository;
import com.graphql.repository.BookRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.server.WebGraphQlHandler;
import org.springframework.graphql.test.tester.WebGraphQlTester;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Full integration test using @SpringBootTest + H2 (in-memory).
 * Uses GraphQlTester backed by ExecutionGraphQlService (no HTTP layer) —
 * the correct approach for a servlet-stack Spring for GraphQL app.
 *
 * Tests the complete stack: controller → service → repository → H2.
 */
@SpringBootTest
@ActiveProfiles("test")
class GraphQlIntegrationTest {

    @Autowired
    private WebGraphQlHandler webGraphQlHandler;

    @Autowired
    private AuthorRepository authorRepository;

    @Autowired
    private BookRepository bookRepository;

    private WebGraphQlTester graphQlTester;

    @BeforeEach
    void setUp() {
        graphQlTester = WebGraphQlTester.create(webGraphQlHandler);
        bookRepository.deleteAll();
        authorRepository.deleteAll();
    }

    // ─── Author CRUD ──────────────────────────────────────────────────────────

    @Test
    void createAuthor_andQueryBack() {
        String mutation = """
                    mutation CreateAuthor($input: CreateAuthorInput!) {
                      createAuthor(input: $input) {
                        author {
                          id
                          name
                          email
                        }
                        errors { message code }
                      }
                    }
                """;

        graphQlTester.document(mutation)
                .variable("input", Map.of("name", "Isaac Asimov",
                        "email", "asimov@example.com", "bio", "Sci-fi master"))
                .execute()
                .path("createAuthor.author.name").entity(String.class).isEqualTo("Isaac Asimov")
                .path("createAuthor.author.email").entity(String.class).isEqualTo("asimov@example.com")
                .path("createAuthor.errors").entityList(Object.class).hasSize(0);

        assertThat(authorRepository.findAll()).hasSize(1);
    }

    @Test
    void createAuthor_duplicateEmail_returnsError() {
        Author existing = authorRepository.save(new Author("Existing", "dup@test.com", "Bio"));

        String mutation = """
                    mutation CreateAuthor($input: CreateAuthorInput!) {
                      createAuthor(input: $input) {
                        author { id }
                        errors { message code field }
                      }
                    }
                """;

        graphQlTester.document(mutation)
                .variable("input", Map.of("name", "Duplicate", "email", "dup@test.com", "bio", ""))
                .execute()
                .path("createAuthor.errors[0].code").entity(String.class).isEqualTo("DUPLICATE_EMAIL");
    }

    @Test
    void queryAuthors_returnsAll() {
        authorRepository.save(new Author("Author A", "a@test.com", ""));
        authorRepository.save(new Author("Author B", "b@test.com", ""));

        graphQlTester.document("{ authors { id name email } }")
                .execute()
                .path("authors").entityList(Object.class).hasSize(2);
    }

    @Test
    void updateAuthor_changesName() {
        Author saved = authorRepository.save(new Author("Old Name", "update@test.com", "Bio"));

        graphQlTester.document("""
                    mutation Update($id: ID!, $input: UpdateAuthorInput!) {
                      updateAuthor(id: $id, input: $input) {
                        author { name }
                        errors { message }
                      }
                    }
                """)
                .variable("id", saved.getId())
                .variable("input", Map.of("name", "New Name"))
                .execute()
                .path("updateAuthor.author.name").entity(String.class).isEqualTo("New Name");
    }

    @Test
    void deleteAuthor_removesFromDb() {
        Author saved = authorRepository.save(new Author("To Delete", "delete@test.com", "Bio"));

        graphQlTester.document("mutation { deleteAuthor(id: " + saved.getId() + ") }")
                .execute()
                .path("deleteAuthor").entity(Boolean.class).isEqualTo(true);

        assertThat(authorRepository.existsById(saved.getId())).isFalse();
    }

    // ─── Book CRUD ────────────────────────────────────────────────────────────

    @Test
    void createBook_andQueryByFilter() {
        Author author = authorRepository.save(new Author("Ray Bradbury", "rb@test.com", "Bio"));

        // createBook mutation
        graphQlTester.document("""
                    mutation CreateBook($input: CreateBookInput!) {
                      createBook(input: $input) {
                        book { id title genre rating }
                        errors { message }
                      }
                    }
                """)
                .variable("input", Map.of(
                        "title", "Fahrenheit 451",
                        "genre", "FICTION",
                        "authorId", author.getId(),
                        "publishedDate", "1953-10-19",
                        "pages", 158,
                        "rating", 4.5
                ))
                .execute()
                .path("createBook.book.title").entity(String.class).isEqualTo("Fahrenheit 451")
                .path("createBook.book.genre").entity(String.class).isEqualTo("FICTION")
                .path("createBook.errors").entityList(Object.class).hasSize(0);

        assertThat(bookRepository.findAll()).hasSize(1);
    }

    @Test
    void queryBooks_withPagination_returnsConnection() {
        Author author = authorRepository.save(new Author("Jules Verne", "jv@test.com", "Bio"));
        bookRepository.save(new Book("20,000 Leagues", Book.Genre.FICTION, author,
                LocalDate.of(1870, 1, 1), 400, 4.3));
        bookRepository.save(new Book("Journey to Center", Book.Genre.FICTION, author,
                LocalDate.of(1864, 1, 1), 183, 4.1));

        graphQlTester.document("""
                    {
                      books(first: 1) {
                        totalCount
                        edges {
                          node { title }
                        }
                        pageInfo {
                          hasNextPage
                        }
                      }
                    }
                """)
                .execute()
                .path("books.totalCount").entity(Integer.class).isEqualTo(2)
                .path("books.edges").entityList(Object.class).hasSize(1)
                .path("books.pageInfo.hasNextPage").entity(Boolean.class).isEqualTo(true);
    }

    @Test
    void queryBook_notFound_returnsError() {
        graphQlTester.document("{ book(id: 9999) { title } }")
                .execute()
                .errors()
                .satisfy(errors -> assertThat(errors).isNotEmpty());
    }

    @Test
    void updateBook_changesTitle() {
        Author author = authorRepository.save(new Author("Author", "author@test.com", "Bio"));
        Book book = bookRepository.save(new Book("Old Title", Book.Genre.FICTION, author,
                LocalDate.of(2020, 1, 1), 200, 4.0));

        graphQlTester.document("""
                    mutation UpdateBook($id: ID!, $input: UpdateBookInput!) {
                      updateBook(id: $id, input: $input) {
                        book { title }
                        errors { message }
                      }
                    }
                """)
                .variable("id", book.getId())
                .variable("input", Map.of("title", "Updated Title"))
                .execute()
                .path("updateBook.book.title").entity(String.class).isEqualTo("Updated Title");
    }

    // ─── Post CRUD ────────────────────────────────────────────────────────────

    @Test
    void createPost_andPublish() {
        Author author = authorRepository.save(new Author("Blogger", "blog@test.com", "Bio"));

        // create
        String createdId = graphQlTester.document("""
                    mutation CreatePost($input: CreatePostInput!) {
                      createPost(input: $input) {
                        post { id title status }
                        errors { message }
                      }
                    }
                """)
                .variable("input", Map.of("title", "My First Post",
                        "content", "Content...", "authorId", author.getId()))
                .execute()
                .path("createPost.post.id").entity(String.class).get();

        // publish
        graphQlTester.document("""
                    mutation PublishPost($id: ID!) {
                      publishPost(id: $id) {
                        post { id status }
                        errors { message }
                      }
                    }
                """)
                .variable("id", Long.parseLong(createdId))
                .execute()
                .path("publishPost.post.status").entity(String.class).isEqualTo("PUBLISHED");
    }

    @Test
    void queryPosts_byStatus() {
        Author author = authorRepository.save(new Author("Writer", "writer@test.com", "Bio"));

        // Create post via mutation so service creates it properly
        graphQlTester.document("""
                    mutation {
                      createPost(input: {title: "Draft Post", content: "...", authorId: %d}) {
                        post { id }
                      }
                    }
                """.formatted(author.getId()))
                .execute();

        graphQlTester.document("""
                    {
                      posts(status: DRAFT) {
                        id
                        title
                        status
                      }
                    }
                """)
                .execute()
                .path("posts").entityList(Object.class).satisfies(list ->
                        assertThat(list.size()).isGreaterThanOrEqualTo(1));
    }
}
