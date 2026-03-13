package com.graphql.service;

import com.graphql.dto.BookDto.CreateAuthorInput;
import com.graphql.dto.BookDto.UpdateAuthorInput;
import com.graphql.entity.Author;
import com.graphql.repository.AuthorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
@Transactional(readOnly = true)
public class AuthorService {

    private final AuthorRepository authorRepository;

    public AuthorService(AuthorRepository authorRepository) {
        this.authorRepository = authorRepository;
    }

    public List<Author> findAll() {
        return authorRepository.findAll();
    }

    public Author findById(Long id) {
        return authorRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Author not found: " + id));
    }

    public List<Author> findAllByIds(List<Long> ids) {
        return authorRepository.findAllByIdIn(ids);
    }

    @Transactional
    public Author create(CreateAuthorInput input) {
        if (authorRepository.existsByEmail(input.email())) {
            throw new IllegalArgumentException("Email already in use: " + input.email());
        }
        return authorRepository.save(new Author(input.name(), input.email(), input.bio()));
    }

    @Transactional
    public Author update(Long id, UpdateAuthorInput input) {
        Author author = findById(id);
        if (input.name() != null) author.setName(input.name());
        if (input.email() != null) {
            if (!input.email().equals(author.getEmail()) &&
                    authorRepository.existsByEmail(input.email())) {
                throw new IllegalArgumentException("Email already in use: " + input.email());
            }
            author.setEmail(input.email());
        }
        if (input.bio() != null) author.setBio(input.bio());
        return authorRepository.save(author);
    }

    @Transactional
    public boolean delete(Long id) {
        if (!authorRepository.existsById(id)) {
            throw new NoSuchElementException("Author not found: " + id);
        }
        authorRepository.deleteById(id);
        return true;
    }
}
