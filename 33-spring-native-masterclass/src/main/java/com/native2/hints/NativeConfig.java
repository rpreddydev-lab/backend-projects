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
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.ImportRuntimeHints;

/**
 * Native-image configuration class.
 *
 * <ul>
 *   <li>{@code @ImportRuntimeHints} — imports our custom RuntimeHintsRegistrar so
 *       reflection/resource/proxy hints are included in the native image.</li>
 *   <li>{@code @RegisterReflectionForBinding} — tells Spring AOT to generate
 *       reflection metadata for Jackson-serialisable types (DTOs + entities).
 *       This is a declarative alternative to registering hints programmatically.</li>
 * </ul>
 *
 * Only required for GraalVM {@code native-image} builds; has no effect at JVM runtime.
 */
@Configuration
@ImportRuntimeHints(NativeRuntimeHints.class)
@RegisterReflectionForBinding({
        Product.class,
        Order.class,
        OrderItem.class,
        OrderStatus.class,
        ProductRequest.class,
        ProductResponse.class,
        OrderRequest.class,
        OrderResponse.class,
        OrderItemRequest.class,
        OrderItemResponse.class
})
public class NativeConfig {
    // No bean definitions needed — this class exists purely for AOT metadata.
}
