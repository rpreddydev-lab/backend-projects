package com.oauth2.service;

import com.oauth2.domain.Article;
import com.oauth2.domain.ArticleRepository;
import com.oauth2.dto.ArticleRequest;
import com.oauth2.dto.ArticleResponse;
import com.oauth2.exception.ArticleNotFoundException;
import com.oauth2.exception.ForbiddenException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class ArticleService {

    private final ArticleRepository articleRepository;

    public List<ArticleResponse> findAll() {
        return articleRepository.findAll().stream().map(this::toResponse).toList();
    }

    public ArticleResponse findById(Long id) {
        return articleRepository.findById(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ArticleNotFoundException(id));
    }

    public List<ArticleResponse> findByAuthor(String authorId) {
        return articleRepository.findByAuthorId(authorId).stream().map(this::toResponse).toList();
    }

    @Transactional
    public ArticleResponse create(ArticleRequest request, String authorId) {
        Article article = Article.builder()
                .title(request.getTitle())
                .content(request.getContent())
                .authorId(authorId)
                .build();
        Article saved = articleRepository.save(article);
        log.info("Article {} created by {}", saved.getId(), authorId);
        return toResponse(saved);
    }

    @Transactional
    public ArticleResponse update(Long id, ArticleRequest request, String requesterId, boolean isAdmin) {
        Article article = articleRepository.findById(id)
                .orElseThrow(() -> new ArticleNotFoundException(id));
        if (!isAdmin && !article.getAuthorId().equals(requesterId)) {
            throw new ForbiddenException("Only the author or an admin can update this article");
        }
        article.setTitle(request.getTitle());
        article.setContent(request.getContent());
        return toResponse(articleRepository.save(article));
    }

    @Transactional
    public void delete(Long id, String requesterId, boolean isAdmin) {
        Article article = articleRepository.findById(id)
                .orElseThrow(() -> new ArticleNotFoundException(id));
        if (!isAdmin && !article.getAuthorId().equals(requesterId)) {
            throw new ForbiddenException("Only the author or an admin can delete this article");
        }
        articleRepository.delete(article);
    }

    private ArticleResponse toResponse(Article a) {
        return ArticleResponse.builder()
                .id(a.getId())
                .title(a.getTitle())
                .content(a.getContent())
                .authorId(a.getAuthorId())
                .createdAt(a.getCreatedAt())
                .build();
    }
}
