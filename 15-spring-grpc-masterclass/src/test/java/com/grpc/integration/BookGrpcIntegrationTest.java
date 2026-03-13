package com.grpc.integration;

import com.grpc.proto.*;
import com.grpc.repository.BookRepository;
import net.devh.boot.grpc.client.inject.GrpcClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test: uses the real Spring context with H2 + in-process gRPC channel.
 * application-test.yml sets grpc.server.in-process-name=test
 * and grpc.client.inProcess channel.
 */
@SpringBootTest(properties = {
        "grpc.server.in-process-name=test",
        "grpc.server.port=-1",
        "grpc.client.inProcess.address=in-process:test",
        "grpc.client.inProcess.negotiation-type=PLAINTEXT"
})
@ActiveProfiles("test")
class BookGrpcIntegrationTest {

    @GrpcClient("inProcess")
    private BookServiceGrpc.BookServiceBlockingStub stub;

    @Autowired
    private BookRepository bookRepository;

    @BeforeEach
    void clearDb() {
        bookRepository.deleteAll();
    }

    @Test
    void createAndGetBook() {
        Book created = stub.createBook(CreateBookRequest.newBuilder()
                .setTitle("Domain-Driven Design")
                .setAuthor("Eric Evans")
                .setGenre(Genre.TECHNOLOGY)
                .setPrice(49.99)
                .build());

        assertThat(created.getId()).isPositive();
        assertThat(created.getTitle()).isEqualTo("Domain-Driven Design");

        Book fetched = stub.getBook(GetBookRequest.newBuilder().setId(created.getId()).build());
        assertThat(fetched.getAuthor()).isEqualTo("Eric Evans");
    }

    @Test
    void updateBook_changesFields() {
        Book created = stub.createBook(CreateBookRequest.newBuilder()
                .setTitle("Old Title")
                .setAuthor("Author")
                .setGenre(Genre.FICTION)
                .setPrice(10.0)
                .build());

        Book updated = stub.updateBook(UpdateBookRequest.newBuilder()
                .setId(created.getId())
                .setTitle("New Title")
                .setPrice(25.0)
                .build());

        assertThat(updated.getTitle()).isEqualTo("New Title");
        assertThat(updated.getPrice()).isEqualTo(25.0);
    }

    @Test
    void deleteBook_removesFromDb() {
        Book created = stub.createBook(CreateBookRequest.newBuilder()
                .setTitle("To Delete")
                .setAuthor("Author")
                .setGenre(Genre.HISTORY)
                .setPrice(5.0)
                .build());

        DeleteBookResponse resp = stub.deleteBook(
                DeleteBookRequest.newBuilder().setId(created.getId()).build());
        assertThat(resp.getSuccess()).isTrue();
        assertThat(bookRepository.findById(created.getId())).isEmpty();
    }

    @Test
    void listBooks_serverStreaming() {
        stub.createBook(CreateBookRequest.newBuilder().setTitle("A").setAuthor("X").setGenre(Genre.FICTION).setPrice(1.0).build());
        stub.createBook(CreateBookRequest.newBuilder().setTitle("B").setAuthor("Y").setGenre(Genre.FICTION).setPrice(2.0).build());
        stub.createBook(CreateBookRequest.newBuilder().setTitle("C").setAuthor("Z").setGenre(Genre.SCIENCE).setPrice(3.0).build());

        List<Book> fictionBooks = new ArrayList<>();
        stub.listBooks(ListBooksRequest.newBuilder().setGenre(Genre.FICTION).build())
                .forEachRemaining(fictionBooks::add);

        assertThat(fictionBooks).hasSize(2);
        assertThat(fictionBooks).allMatch(b -> b.getGenre() == Genre.FICTION);
    }

    @Test
    void listBooks_allGenres() {
        stub.createBook(CreateBookRequest.newBuilder().setTitle("X").setAuthor("A").setGenre(Genre.HISTORY).setPrice(1.0).build());
        stub.createBook(CreateBookRequest.newBuilder().setTitle("Y").setAuthor("B").setGenre(Genre.SCIENCE).setPrice(2.0).build());

        List<Book> all = new ArrayList<>();
        stub.listBooks(ListBooksRequest.newBuilder().setGenre(Genre.UNKNOWN).build())
                .forEachRemaining(all::add);

        assertThat(all).hasSize(2);
    }
}
