package com.graphql.config;

import com.graphql.entity.Author;
import com.graphql.entity.Book;
import com.graphql.entity.Comment;
import com.graphql.entity.Post;
import com.graphql.repository.AuthorRepository;
import com.graphql.repository.BookRepository;
import com.graphql.repository.PostRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.time.LocalDate;

@Configuration
@Profile("!test")
public class DataInitializer {

    @Bean
    CommandLineRunner initData(AuthorRepository authorRepo,
                               BookRepository bookRepo,
                               PostRepository postRepo) {
        return args -> {
            // Authors
            Author tolkien = authorRepo.save(new Author(
                    "J.R.R. Tolkien", "tolkien@example.com",
                    "Author of The Lord of the Rings"));
            Author martin = authorRepo.save(new Author(
                    "George R.R. Martin", "martin@example.com",
                    "Author of A Song of Ice and Fire"));
            Author knuth = authorRepo.save(new Author(
                    "Donald Knuth", "knuth@example.com",
                    "Computer scientist and author of The Art of Computer Programming"));

            // Books
            bookRepo.save(new Book("The Fellowship of the Ring",
                    Book.Genre.FICTION, tolkien,
                    LocalDate.of(1954, 7, 29), 423, 4.9));
            bookRepo.save(new Book("The Two Towers",
                    Book.Genre.FICTION, tolkien,
                    LocalDate.of(1954, 11, 11), 352, 4.8));
            bookRepo.save(new Book("A Game of Thrones",
                    Book.Genre.FICTION, martin,
                    LocalDate.of(1996, 8, 1), 694, 4.7));
            bookRepo.save(new Book("The Art of Computer Programming",
                    Book.Genre.TECHNOLOGY, knuth,
                    LocalDate.of(1968, 1, 1), 672, 4.6));

            // Posts
            Post post1 = new Post("On World-building", "Deep-dive into middle-earth creation...", tolkien);
            post1.setStatus(Post.Status.PUBLISHED);
            post1 = postRepo.save(post1);
            Comment comment1 = new Comment("Absolutely fascinating!", post1);
            post1.getComments().add(comment1);
            postRepo.save(post1);

            Post post2 = new Post("Writing Morally Complex Characters", "How to write characters with depth...", martin);
            post2.setStatus(Post.Status.PUBLISHED);
            postRepo.save(post2);

            Post draft = new Post("Upcoming Projects", "I will be announcing...", tolkien);
            postRepo.save(draft);
        };
    }
}
