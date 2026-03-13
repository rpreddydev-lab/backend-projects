package com.grpc.service;

import com.grpc.entity.BookEntity;
import com.grpc.proto.*;
import com.grpc.repository.BookRepository;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * gRPC service implementation demonstrating all four RPC patterns:
 * 1. Unary (GetBook, CreateBook, UpdateBook, DeleteBook)
 * 2. Server-streaming (ListBooks)
 * 3. Client-streaming (CreateBooks)
 * 4. Bidirectional streaming (BookChat)
 */
@GrpcService
@Transactional
public class BookGrpcService extends BookServiceGrpc.BookServiceImplBase {

    private static final Logger log = LoggerFactory.getLogger(BookGrpcService.class);

    private final BookRepository bookRepository;

    public BookGrpcService(BookRepository bookRepository) {
        this.bookRepository = bookRepository;
    }

    // ── Unary: GetBook ─────────────────────────────────────────────────────────

    @Override
    public void getBook(GetBookRequest request, StreamObserver<Book> responseObserver) {
        log.info("getBook: id={}", request.getId());
        bookRepository.findById(request.getId())
                .ifPresentOrElse(
                        entity -> {
                            responseObserver.onNext(toProto(entity));
                            responseObserver.onCompleted();
                        },
                        () -> responseObserver.onError(
                                Status.NOT_FOUND
                                        .withDescription("Book not found: " + request.getId())
                                        .asRuntimeException()
                        )
                );
    }

    // ── Unary: CreateBook ──────────────────────────────────────────────────────

    @Override
    public void createBook(CreateBookRequest request, StreamObserver<Book> responseObserver) {
        log.info("createBook: title={}", request.getTitle());
        if (request.getTitle().isBlank()) {
            responseObserver.onError(
                    Status.INVALID_ARGUMENT.withDescription("Title must not be blank").asRuntimeException());
            return;
        }
        BookEntity entity = new BookEntity(
                request.getTitle(),
                request.getAuthor(),
                request.getIsbn(),
                request.getPrice(),
                request.getGenre().name()
        );
        BookEntity saved = bookRepository.save(entity);
        responseObserver.onNext(toProto(saved));
        responseObserver.onCompleted();
    }

    // ── Unary: UpdateBook ──────────────────────────────────────────────────────

    @Override
    public void updateBook(UpdateBookRequest request, StreamObserver<Book> responseObserver) {
        bookRepository.findById(request.getId())
                .ifPresentOrElse(
                        entity -> {
                            if (!request.getTitle().isBlank()) entity.setTitle(request.getTitle());
                            if (!request.getAuthor().isBlank()) entity.setAuthor(request.getAuthor());
                            if (request.getPrice() > 0) entity.setPrice(request.getPrice());
                            BookEntity saved = bookRepository.save(entity);
                            responseObserver.onNext(toProto(saved));
                            responseObserver.onCompleted();
                        },
                        () -> responseObserver.onError(
                                Status.NOT_FOUND
                                        .withDescription("Book not found: " + request.getId())
                                        .asRuntimeException()
                        )
                );
    }

    // ── Unary: DeleteBook ──────────────────────────────────────────────────────

    @Override
    public void deleteBook(DeleteBookRequest request, StreamObserver<DeleteBookResponse> responseObserver) {
        if (bookRepository.existsById(request.getId())) {
            bookRepository.deleteById(request.getId());
            responseObserver.onNext(DeleteBookResponse.newBuilder()
                    .setSuccess(true)
                    .setMessage("Book " + request.getId() + " deleted")
                    .build());
        } else {
            responseObserver.onNext(DeleteBookResponse.newBuilder()
                    .setSuccess(false)
                    .setMessage("Book not found: " + request.getId())
                    .build());
        }
        responseObserver.onCompleted();
    }

    // ── Server-streaming: ListBooks ────────────────────────────────────────────

    @Override
    public void listBooks(ListBooksRequest request, StreamObserver<Book> responseObserver) {
        log.info("listBooks: genre={}, pageSize={}", request.getGenre(), request.getPageSize());
        List<BookEntity> books = request.getGenre() == Genre.UNKNOWN
                ? bookRepository.findAll()
                : bookRepository.findByGenre(request.getGenre().name());

        int limit = request.getPageSize() > 0 ? request.getPageSize() : Integer.MAX_VALUE;
        books.stream()
                .limit(limit)
                .forEach(b -> responseObserver.onNext(toProto(b)));
        responseObserver.onCompleted();
    }

    // ── Client-streaming: CreateBooks ──────────────────────────────────────────

    @Override
    public StreamObserver<CreateBookRequest> createBooks(StreamObserver<CreateBooksResponse> responseObserver) {
        return new StreamObserver<>() {
            private int count = 0;

            @Override
            public void onNext(CreateBookRequest req) {
                BookEntity entity = new BookEntity(
                        req.getTitle(), req.getAuthor(), req.getIsbn(),
                        req.getPrice(), req.getGenre().name());
                bookRepository.save(entity);
                count++;
            }

            @Override
            public void onError(Throwable t) {
                log.error("Error in createBooks stream", t);
            }

            @Override
            public void onCompleted() {
                responseObserver.onNext(CreateBooksResponse.newBuilder()
                        .setCreatedCount(count)
                        .setMessage("Successfully created " + count + " books")
                        .build());
                responseObserver.onCompleted();
            }
        };
    }

    // ── Bidirectional: BookChat ────────────────────────────────────────────────

    @Override
    public StreamObserver<BookChatMessage> bookChat(StreamObserver<BookChatMessage> responseObserver) {
        return new StreamObserver<>() {
            @Override
            public void onNext(BookChatMessage msg) {
                log.debug("Chat from {}: {}", msg.getUser(), msg.getMessage());
                // Echo back with server prefix
                responseObserver.onNext(BookChatMessage.newBuilder()
                        .setUser("server")
                        .setMessage("📚 Echo: " + msg.getMessage())
                        .build());
            }

            @Override
            public void onError(Throwable t) {
                log.error("Error in bookChat stream", t);
            }

            @Override
            public void onCompleted() {
                responseObserver.onCompleted();
            }
        };
    }

    // ── Mapper ─────────────────────────────────────────────────────────────────

    public static Book toProto(BookEntity e) {
        Genre genre;
        try {
            genre = Genre.valueOf(e.getGenre());
        } catch (IllegalArgumentException ex) {
            genre = Genre.UNKNOWN;
        }
        return Book.newBuilder()
                .setId(e.getId())
                .setTitle(e.getTitle())
                .setAuthor(e.getAuthor())
                .setIsbn(e.getIsbn() != null ? e.getIsbn() : "")
                .setPrice(e.getPrice() != null ? e.getPrice() : 0.0)
                .setGenre(genre)
                .setAvailable(e.isAvailable())
                .build();
    }
}
