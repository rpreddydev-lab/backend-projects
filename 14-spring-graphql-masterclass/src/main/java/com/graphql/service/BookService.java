package com.graphql.service;

import com.graphql.dto.BookDto.BookFilter;
import com.graphql.dto.BookDto.CreateBookInput;
import com.graphql.dto.BookDto.UpdateBookInput;
import com.graphql.dto.ConnectionDto;
import com.graphql.dto.ConnectionDto.BookConnection;
import com.graphql.dto.ConnectionDto.BookEdge;
import com.graphql.dto.ConnectionDto.PageInfo;
import com.graphql.entity.Author;
import com.graphql.entity.Book;
import com.graphql.repository.BookRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional(readOnly = true)
public class BookService {

    private final BookRepository bookRepository;
    private final AuthorService authorService;

    public BookService(BookRepository bookRepository, AuthorService authorService) {
        this.bookRepository = bookRepository;
        this.authorService = authorService;
    }

    public Book findById(Long id) {
        return bookRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Book not found: " + id));
    }

    public List<Book> findByAuthorId(Long authorId) {
        return bookRepository.findByAuthorId(authorId);
    }

    /**
     * Cursor-based pagination with optional filter.
     * 'after' cursor points to the last seen book id.
     * 'first' is the page size (default 10).
     */
    public BookConnection findAll(BookFilter filter, Integer first, String after) {
        int pageSize = first != null ? first : 10;
        int pageNumber = 0;

        // Determine page from cursor
        if (after != null) {
            Long cursorId = ConnectionDto.decodeCursor(after);
            // Simple implementation: find index of cursor element and advance
            List<Book> all = bookRepository.findAll();
            int cursorIndex = -1;
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).getId().equals(cursorId)) { cursorIndex = i; break; }
            }
            pageNumber = cursorIndex >= 0 ? (cursorIndex + 1) / pageSize : 0;
        }

        Book.Genre genre = filter != null ? filter.genre() : null;
        Long authorId = filter != null ? filter.authorId() : null;
        Double minRating = filter != null ? filter.minRating() : null;

        Page<Book> page = bookRepository.findWithFilter(genre, authorId, minRating,
                PageRequest.of(pageNumber, pageSize));

        List<BookEdge> edges = page.getContent().stream()
                .map(b -> new BookEdge(b, ConnectionDto.encodeCursor(b.getId())))
                .toList();

        String startCursor = edges.isEmpty() ? null : edges.getFirst().cursor();
        String endCursor = edges.isEmpty() ? null : edges.getLast().cursor();

        PageInfo pageInfo = new PageInfo(
                page.hasNext(),
                page.hasPrevious(),
                startCursor,
                endCursor
        );

        return new BookConnection(edges, pageInfo, (int) page.getTotalElements());
    }

    @Transactional
    public Book create(CreateBookInput input) {
        Author author = authorService.findById(input.authorId());
        Book book = new Book(input.title(), input.genre(), author,
                input.publishedDate(), input.pages(), input.rating());
        return bookRepository.save(book);
    }

    @Transactional
    public Book update(Long id, UpdateBookInput input) {
        Book book = findById(id);
        if (input.title() != null) book.setTitle(input.title());
        if (input.genre() != null) book.setGenre(input.genre());
        if (input.publishedDate() != null) book.setPublishedDate(input.publishedDate());
        if (input.pages() != null) book.setPages(input.pages());
        if (input.rating() != null) book.setRating(input.rating());
        return bookRepository.save(book);
    }

    @Transactional
    public boolean delete(Long id) {
        if (!bookRepository.existsById(id)) {
            throw new NoSuchElementException("Book not found: " + id);
        }
        bookRepository.deleteById(id);
        return true;
    }
}
