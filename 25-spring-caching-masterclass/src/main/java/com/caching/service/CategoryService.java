package com.caching.service;

import com.caching.exception.ResourceNotFoundException;
import com.caching.model.Category;
import com.caching.repository.CategoryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * CategoryService — demonstrates:
 * 1. @CacheConfig at class level to avoid repeating cacheNames
 * 2. @Cacheable for read operations
 * 3. @CacheEvict to invalidate on write
 * 4. allEntries = true to clear the whole cache on bulk updates
 */
@Service
@CacheConfig(cacheNames = "categories")
public class CategoryService {

    private static final Logger log = LoggerFactory.getLogger(CategoryService.class);

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    /**
     * @Cacheable — returns cached result if key exists; otherwise calls DB.
     * Key defaults to the method parameter (categoryId).
     */
    @Cacheable(key = "#categoryId")
    public Category getCategoryById(Long categoryId) {
        log.info("[DB HIT] Loading category {} from database", categoryId);
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + categoryId));
    }

    /**
     * @Cacheable on a collection — key is a fixed string since no params.
     */
    @Cacheable(key = "'all'")
    public List<Category> getAllCategories() {
        log.info("[DB HIT] Loading all categories from database");
        return categoryRepository.findAll();
    }

    /**
     * @CacheEvict — evicts the specific entry and 'all' list on create.
     * beforeInvocation = false (default): evicts only if method succeeds.
     */
    @Transactional
    @CacheEvict(key = "'all'")
    public Category createCategory(String name, String description) {
        if (categoryRepository.findByName(name).isPresent()) {
            throw new IllegalArgumentException("Category already exists: " + name);
        }
        Category category = new Category(name, description);
        Category saved = categoryRepository.save(category);
        log.info("Created category '{}' (id={}), evicted 'all' cache", name, saved.getId());
        return saved;
    }

    /**
     * @CacheEvict with allEntries=true — nukes the entire 'categories' cache.
     * Useful after a bulk import or migration.
     */
    @Transactional
    @CacheEvict(allEntries = true)
    public Category updateCategory(Long id, String name, String description) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        category.setName(name);
        category.setDescription(description);
        Category updated = categoryRepository.save(category);
        log.info("Updated category {} — entire 'categories' cache cleared", id);
        return updated;
    }

    /**
     * @CacheEvict with allEntries=true on delete.
     */
    @Transactional
    @CacheEvict(allEntries = true)
    public void deleteCategory(Long id) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Category not found: " + id));
        categoryRepository.delete(category);
        log.info("Deleted category {} — entire 'categories' cache cleared", id);
    }
}
