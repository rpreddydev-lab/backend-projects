package com.native2.hints;

import com.native2.api.dto.OrderItemRequest;
import com.native2.api.dto.OrderItemResponse;
import com.native2.api.dto.OrderRequest;
import com.native2.api.dto.OrderResponse;
import com.native2.api.dto.ProductRequest;
import com.native2.api.dto.ProductResponse;
import com.native2.domain.Order;
import com.native2.domain.OrderItem;
import com.native2.domain.OrderStatus;
import com.native2.domain.Product;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * NativeRuntimeHints — registers all types that need runtime reflection
 * when the application runs as a GraalVM native image.
 *
 * Key categories:
 *  - INVOKE_PUBLIC_METHODS       : needed for Jackson serialization/deserialization
 *  - INVOKE_DECLARED_CONSTRUCTORS: needed for object instantiation via reflection
 *  - DECLARED_FIELDS             : needed for field-based access (e.g., Hibernate)
 *
 * Registered via @ImportRuntimeHints on the main application class.
 */
public class NativeRuntimeHints implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(RuntimeHints hints, ClassLoader classLoader) {

        // ── Domain entities ───────────────────────────────────────────────
        registerEntity(hints, Product.class);
        registerEntity(hints, Order.class);
        registerEntity(hints, OrderItem.class);
        hints.reflection().registerType(OrderStatus.class,
                MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.DECLARED_FIELDS);

        // ── API DTOs ──────────────────────────────────────────────────────
        registerDto(hints, ProductRequest.class);
        registerDto(hints, ProductResponse.class);
        registerDto(hints, OrderRequest.class);
        registerDto(hints, OrderResponse.class);
        registerDto(hints, OrderItemRequest.class);
        registerDto(hints, OrderItemResponse.class);

        // ── Classpath resources ───────────────────────────────────────────
        hints.resources().registerPattern("data.sql");
        hints.resources().registerPattern("application.yml");
        hints.resources().registerPattern("native-hints/**");

        // ── JDK proxy hints (Spring AOP interfaces) ───────────────────────
        // Uncomment if interface-based proxying is needed for specific types
        // hints.proxies().registerJdkProxy(MyService.class);
    }

    private void registerEntity(RuntimeHints hints, Class<?> type) {
        hints.reflection().registerType(type,
                MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS,
                MemberCategory.DECLARED_FIELDS);
    }

    private void registerDto(RuntimeHints hints, Class<?> type) {
        hints.reflection().registerType(type,
                MemberCategory.INVOKE_PUBLIC_METHODS,
                MemberCategory.INVOKE_DECLARED_CONSTRUCTORS,
                MemberCategory.DECLARED_FIELDS);
    }
}
