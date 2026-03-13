package com.grpc.service;

import com.grpc.proto.*;
import com.grpc.repository.BookRepository;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.inprocess.InProcessChannelBuilder;
import io.grpc.inprocess.InProcessServerBuilder;
import io.grpc.stub.StreamObserver;
import io.grpc.testing.GrpcCleanupRule;
import org.junit.Rule;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for BookGrpcService using a real gRPC in-process channel.
 * No Spring context — pure JUnit + Mockito.
 */
@ExtendWith(MockitoExtension.class)
class BookGrpcServiceTest {

    @Mock
    private BookRepository bookRepository;

    private BookServiceGrpc.BookServiceBlockingStub blockingStub;
    private BookServiceGrpc.BookServiceStub asyncStub;

    private io.grpc.Server server;
    private io.grpc.ManagedChannel channel;

    @BeforeEach
    void setUp() throws Exception {
        String serverName = InProcessServerBuilder.generateName();

        server = InProcessServerBuilder.forName(serverName)
                .directExecutor()
                .addService(new BookGrpcService(bookRepository))
                .build()
                .start();

        channel = InProcessChannelBuilder.forName(serverName)
                .directExecutor()
                .build();

        blockingStub = BookServiceGrpc.newBlockingStub(channel);
        asyncStub = BookServiceGrpc.newStub(channel);
    }

    @AfterEach
    void tearDown() throws InterruptedException {
        channel.shutdown().awaitTermination(5, TimeUnit.SECONDS);
        server.shutdown().awaitTermination(5, TimeUnit.SECONDS);
    }

    // ── Unary: GetBook ─────────────────────────────────────────────────────────

    @Test
    void getBook_found_returnsBook() {
        var entity = buildEntity(1L, "Clean Code", "Martin", "TECHNOLOGY");
        when(bookRepository.findById(1L)).thenReturn(Optional.of(entity));

        Book result = blockingStub.getBook(GetBookRequest.newBuilder().setId(1L).build());
        assertThat(result.getTitle()).isEqualTo("Clean Code");
        assertThat(result.getGenre()).isEqualTo(Genre.TECHNOLOGY);
    }

    @Test
    void getBook_notFound_throwsNotFound() {
        when(bookRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                blockingStub.getBook(GetBookRequest.newBuilder().setId(99L).build())
        ).isInstanceOf(StatusRuntimeException.class)
                .satisfies(e -> assertThat(((StatusRuntimeException) e).getStatus().getCode())
                        .isEqualTo(Status.NOT_FOUND.getCode()));
    }

    // ── Unary: CreateBook ──────────────────────────────────────────────────────

    @Test
    void createBook_valid_savesAndReturns() {
        var entity = buildEntity(1L, "Effective Java", "Bloch", "TECHNOLOGY");
        when(bookRepository.save(any())).thenReturn(entity);

        CreateBookRequest req = CreateBookRequest.newBuilder()
                .setTitle("Effective Java")
                .setAuthor("Joshua Bloch")
                .setGenre(Genre.TECHNOLOGY)
                .setPrice(39.99)
                .build();

        Book result = blockingStub.createBook(req);
        assertThat(result.getTitle()).isEqualTo("Effective Java");
        verify(bookRepository).save(any());
    }

    @Test
    void createBook_blankTitle_throwsInvalidArgument() {
        assertThatThrownBy(() ->
                blockingStub.createBook(CreateBookRequest.newBuilder().setTitle("").build())
        ).isInstanceOf(StatusRuntimeException.class)
                .satisfies(e -> assertThat(((StatusRuntimeException) e).getStatus().getCode())
                        .isEqualTo(Status.INVALID_ARGUMENT.getCode()));
    }

    // ── Unary: DeleteBook ──────────────────────────────────────────────────────

    @Test
    void deleteBook_exists_returnsSuccess() {
        when(bookRepository.existsById(1L)).thenReturn(true);

        DeleteBookResponse response = blockingStub.deleteBook(
                DeleteBookRequest.newBuilder().setId(1L).build());
        assertThat(response.getSuccess()).isTrue();
        verify(bookRepository).deleteById(1L);
    }

    @Test
    void deleteBook_notExists_returnsFailure() {
        when(bookRepository.existsById(99L)).thenReturn(false);

        DeleteBookResponse response = blockingStub.deleteBook(
                DeleteBookRequest.newBuilder().setId(99L).build());
        assertThat(response.getSuccess()).isFalse();
    }

    // ── Server-streaming: ListBooks ────────────────────────────────────────────

    @Test
    void listBooks_noFilter_streamsAll() {
        when(bookRepository.findAll()).thenReturn(List.of(
                buildEntity(1L, "Book A", "Author", "FICTION"),
                buildEntity(2L, "Book B", "Author", "SCIENCE")
        ));

        var iterator = blockingStub.listBooks(
                ListBooksRequest.newBuilder().setGenre(Genre.UNKNOWN).build());

        int count = 0;
        while (iterator.hasNext()) { iterator.next(); count++; }
        assertThat(count).isEqualTo(2);
    }

    @Test
    void listBooks_withGenreFilter_streamsOnlyMatchingBooks() {
        when(bookRepository.findByGenre("TECHNOLOGY")).thenReturn(List.of(
                buildEntity(1L, "Clean Code", "Martin", "TECHNOLOGY")
        ));

        var iterator = blockingStub.listBooks(
                ListBooksRequest.newBuilder().setGenre(Genre.TECHNOLOGY).build());

        int count = 0;
        while (iterator.hasNext()) { iterator.next(); count++; }
        assertThat(count).isEqualTo(1);
    }

    // ── Client-streaming: CreateBooks ──────────────────────────────────────────

    @Test
    void createBooks_streamsMultiple_returnsSummary() throws Exception {
        when(bookRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<CreateBooksResponse> responseRef = new AtomicReference<>();

        StreamObserver<CreateBookRequest> requestObserver = asyncStub.createBooks(
                new StreamObserver<>() {
                    @Override public void onNext(CreateBooksResponse value) { responseRef.set(value); }
                    @Override public void onError(Throwable t) { latch.countDown(); }
                    @Override public void onCompleted() { latch.countDown(); }
                });

        requestObserver.onNext(CreateBookRequest.newBuilder().setTitle("A").setAuthor("X").setGenre(Genre.FICTION).build());
        requestObserver.onNext(CreateBookRequest.newBuilder().setTitle("B").setAuthor("Y").setGenre(Genre.SCIENCE).build());
        requestObserver.onNext(CreateBookRequest.newBuilder().setTitle("C").setAuthor("Z").setGenre(Genre.HISTORY).build());
        requestObserver.onCompleted();

        assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(responseRef.get().getCreatedCount()).isEqualTo(3);
        verify(bookRepository, times(3)).save(any());
    }

    // ── Bidirectional: BookChat ────────────────────────────────────────────────

    @Test
    void bookChat_echoesMessages() throws Exception {
        CountDownLatch latch = new CountDownLatch(2);
        AtomicInteger echoCount = new AtomicInteger(0);

        StreamObserver<BookChatMessage> requestObserver = asyncStub.bookChat(
                new StreamObserver<>() {
                    @Override public void onNext(BookChatMessage value) {
                        assertThat(value.getUser()).isEqualTo("server");
                        echoCount.incrementAndGet();
                        latch.countDown();
                    }
                    @Override public void onError(Throwable t) {}
                    @Override public void onCompleted() {}
                });

        requestObserver.onNext(BookChatMessage.newBuilder().setUser("alice").setMessage("Hello!").build());
        requestObserver.onNext(BookChatMessage.newBuilder().setUser("alice").setMessage("Goodbye!").build());
        requestObserver.onCompleted();

        assertThat(latch.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(echoCount.get()).isEqualTo(2);
    }

    // ── Helper ─────────────────────────────────────────────────────────────────

    private com.grpc.entity.BookEntity buildEntity(Long id, String title, String author, String genre) {
        com.grpc.entity.BookEntity e = new com.grpc.entity.BookEntity(title, author, null, 0.0, genre);
        // set id via reflection (no setter needed for tests)
        try {
            var f = com.grpc.entity.BookEntity.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(e, id);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
        return e;
    }
}
