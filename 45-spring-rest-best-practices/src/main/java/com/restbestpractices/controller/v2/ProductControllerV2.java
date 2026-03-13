package com.restbestpractices.controller.v2;

import com.restbestpractices.dto.ProductDto;
import com.restbestpractices.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.hateoas.*;
import org.springframework.hateoas.server.mvc.WebMvcLinkBuilder;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.*;

/**
 * API v2 — HATEOAS-enabled (Hypermedia As The Engine Of Application State).
 * Responses include _links for self, collection, create, update, delete.
 */
@RestController
@RequestMapping("/api/v2/products")
@RequiredArgsConstructor
@Tag(name = "Products V2", description = "Product management — API version 2 with HATEOAS")
public class ProductControllerV2 {

    private final ProductService service;

    @GetMapping
    @Operation(summary = "List products with HATEOAS links")
    public ResponseEntity<CollectionModel<EntityModel<ProductDto>>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("id"));
        Page<ProductDto> products = service.findAll(pageable);

        var models = products.getContent().stream()
                .map(this::toModel)
                .toList();

        Link selfLink = linkTo(methodOn(ProductControllerV2.class).list(page, size)).withSelfRel();
        CollectionModel<EntityModel<ProductDto>> collection = CollectionModel.of(models, selfLink);

        if (products.hasNext()) {
            collection.add(linkTo(methodOn(ProductControllerV2.class).list(page + 1, size)).withRel("next"));
        }
        if (products.hasPrevious()) {
            collection.add(linkTo(methodOn(ProductControllerV2.class).list(page - 1, size)).withRel("prev"));
        }

        return ResponseEntity.ok(collection);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get product with full HATEOAS links")
    public ResponseEntity<EntityModel<ProductDto>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(toModel(service.findById(id)));
    }

    @PostMapping
    @Operation(summary = "Create product — returns HATEOAS model")
    public ResponseEntity<EntityModel<ProductDto>> create(@Valid @RequestBody ProductDto dto) {
        ProductDto created = service.create(dto);
        EntityModel<ProductDto> model = toModel(created);
        return ResponseEntity.created(model.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(model);
    }

    @PutMapping("/{id}")
    public ResponseEntity<EntityModel<ProductDto>> update(@PathVariable Long id, @Valid @RequestBody ProductDto dto) {
        return ResponseEntity.ok(toModel(service.update(id, dto)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    private EntityModel<ProductDto> toModel(ProductDto dto) {
        return EntityModel.of(dto,
                linkTo(methodOn(ProductControllerV2.class).getById(dto.getId())).withSelfRel(),
                linkTo(methodOn(ProductControllerV2.class).list(0, 10)).withRel("products"),
                linkTo(methodOn(ProductControllerV2.class).update(dto.getId(), dto)).withRel("update"),
                linkTo(methodOn(ProductControllerV2.class).delete(dto.getId())).withRel("delete")
        );
    }
}
