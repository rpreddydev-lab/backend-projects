package com.security.keycloak.service;

import com.security.keycloak.model.AuditEvent;
import com.security.keycloak.model.Product;
import com.security.keycloak.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * ProductService — Concept: Method-Level Security with @PreAuthorize / @PostAuthorize
 *
 * Spring Security's method security evaluates SpEL expressions before/after
 * method execution. This provides fine-grained control beyond URL rules.
 *
 * @PreAuthorize  — evaluated BEFORE method invocation.
 *                  If false → AccessDeniedException (403), method not called.
 *
 * @PostAuthorize — evaluated AFTER method invocation.
 *                  If false → AccessDeniedException (403), return value discarded.
 *                  Use to hide resources the caller doesn't own.
 *
 * @Secured       — simpler, role-only check (no SpEL). Legacy but still supported.
 *
 * SpEL security expressions available:
 *   hasRole('admin')               → checks for ROLE_admin
 *   hasAnyRole('manager', 'admin') → either role
 *   hasAuthority('SCOPE_openid')   → exact authority string
 *   isAuthenticated()              → any authenticated principal
 *   #username == authentication.name → check ownership (param named 'username')
 *   returnObject.createdBy == authentication.name → PostAuthorize ownership
 *
 * Method security requires @EnableMethodSecurity on SecurityConfig.
 */
@Service
public class ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductService.class);

    private final ProductRepository productRepository;
    private final AuditService auditService;

    public ProductService(ProductRepository productRepository, AuditService auditService) {
        this.productRepository = productRepository;
        this.auditService = auditService;
    }

    /**
     * Any authenticated user can list products.
     * No @PreAuthorize needed — URL rule in SecurityConfig already requires authentication.
     */
    public List<Product> findAll() {
        auditService.record(AuditEvent.EventType.RESOURCE_READ, "list all products");
        return productRepository.findAll();
    }

    /**
     * @PostAuthorize: after loading, verify the caller can see this product.
     *
     * returnObject is the returned Product. This allows returning 403 instead
     * of 404 for resources that exist but the caller doesn't own — preventing
     * enumeration attacks (don't reveal whether a resource exists).
     *
     * Note: @PostAuthorize always loads from DB; use sparingly for expensive queries.
     */
    @PostAuthorize("hasRole('admin') or returnObject == null or returnObject.createdBy == authentication.name")
    public Product findById(Long id) {
        auditService.record(AuditEvent.EventType.RESOURCE_READ, "get product id=" + id);
        return productRepository.findById(id).orElse(null);
    }

    /**
     * Only managers and admins can create products.
     * The product's createdBy is set from the JWT principal name.
     *
     * @PreAuthorize evaluated before the method runs — saves a DB roundtrip on denial.
     */
    @PreAuthorize("hasAnyRole('manager', 'admin')")
    public Product create(Product product, Authentication authentication) {
        product.setCreatedBy(authentication.getName());
        Product saved = productRepository.save(product);
        auditService.record(AuditEvent.EventType.RESOURCE_WRITE, "created product id=" + saved.getId());
        log.info("[PRODUCT] Created id={} by {}", saved.getId(), authentication.getName());
        return saved;
    }

    /**
     * Managers can update their own products; admins can update any product.
     *
     * SpEL breakdown:
     *   hasRole('admin')        → admins always allowed
     *   OR
     *   hasRole('manager') AND  → managers only if they own it
     *   @productService.isOwner(#id, authentication.name)
     *                           → SpEL can call Spring beans via @beanName
     */
    @PreAuthorize("hasRole('admin') or (hasRole('manager') and @productService.isOwner(#id, authentication.name))")
    public Product update(Long id, Product updates, Authentication authentication) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found: " + id));
        if (updates.getName() != null) product.setName(updates.getName());
        if (updates.getPrice() != null) product.setPrice(updates.getPrice());
        if (updates.getStock() != null) product.setStock(updates.getStock());
        if (updates.getDescription() != null) product.setDescription(updates.getDescription());
        Product saved = productRepository.save(product);
        auditService.record(AuditEvent.EventType.RESOURCE_WRITE, "updated product id=" + id);
        return saved;
    }

    /**
     * Only admins can delete products.
     * Using @PreAuthorize with hasRole — simplest, most readable form.
     */
    @PreAuthorize("hasRole('admin')")
    public void delete(Long id, Authentication authentication) {
        productRepository.deleteById(id);
        auditService.record(AuditEvent.EventType.RESOURCE_DELETE, "deleted product id=" + id);
        log.info("[PRODUCT] Deleted id={} by {}", id, authentication.getName());
    }

    /**
     * Ownership check — called from SpEL via @productService.isOwner(id, name).
     * Must be public for SpEL to invoke it.
     */
    public boolean isOwner(Long productId, String username) {
        return productRepository.findById(productId)
                .map(p -> username.equals(p.getCreatedBy()))
                .orElse(false);
    }
}
