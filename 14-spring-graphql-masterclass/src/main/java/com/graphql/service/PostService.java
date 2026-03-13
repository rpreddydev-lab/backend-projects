package com.graphql.service;

import com.graphql.dto.BookDto.CreatePostInput;
import com.graphql.entity.Author;
import com.graphql.entity.Post;
import com.graphql.repository.PostRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional(readOnly = true)
public class PostService {

    private final PostRepository postRepository;
    private final AuthorService authorService;

    public PostService(PostRepository postRepository, AuthorService authorService) {
        this.postRepository = postRepository;
        this.authorService = authorService;
    }

    public List<Post> findAll() {
        return postRepository.findAll();
    }

    public List<Post> findByStatus(Post.Status status) {
        if (status == null) return postRepository.findAll();
        return postRepository.findByStatus(status);
    }

    public Post findById(Long id) {
        return postRepository.findByIdWithComments(id)
                .orElseThrow(() -> new NoSuchElementException("Post not found: " + id));
    }

    public List<Post> findByAuthorId(Long authorId) {
        return postRepository.findByAuthorId(authorId);
    }

    @Transactional
    public Post create(CreatePostInput input) {
        Author author = authorService.findById(input.authorId());
        Post post = new Post(input.title(), input.content(), author);
        return postRepository.save(post);
    }

    @Transactional
    public Post publish(Long id) {
        Post post = findById(id);
        if (post.getStatus() == Post.Status.PUBLISHED) {
            throw new IllegalStateException("Post is already published: " + id);
        }
        post.setStatus(Post.Status.PUBLISHED);
        post.setCreatedAt(LocalDateTime.now());
        return postRepository.save(post);
    }

    @Transactional
    public boolean delete(Long id) {
        if (!postRepository.existsById(id)) {
            throw new NoSuchElementException("Post not found: " + id);
        }
        postRepository.deleteById(id);
        return true;
    }
}
