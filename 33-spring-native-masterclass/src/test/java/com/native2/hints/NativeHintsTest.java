package com.native2.hints;

import com.native2.domain.Order;
import com.native2.domain.OrderItem;
import com.native2.domain.OrderStatus;
import com.native2.domain.Product;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that {@link NativeRuntimeHints} registers the expected hints.
 *
 * These tests run on the JVM — they do NOT require GraalVM.
 * The RuntimeHintsPredicates API lets us assert hint registration
 * without actually building a native image.
 */
class NativeHintsTest {

    private final NativeRuntimeHints registrar = new NativeRuntimeHints();

    private RuntimeHints buildHints() {
        RuntimeHints hints = new RuntimeHints();
        registrar.registerHints(hints, getClass().getClassLoader());
        return hints;
    }

    @Test
    @DisplayName("Product entity has reflection hints")
    void productReflectionHintsRegistered() {
        RuntimeHints hints = buildHints();
        assertThat(RuntimeHintsPredicates.reflection().onType(Product.class).test(hints)).isTrue();
    }

    @Test
    @DisplayName("Order entity has reflection hints")
    void orderReflectionHintsRegistered() {
        RuntimeHints hints = buildHints();
        assertThat(RuntimeHintsPredicates.reflection().onType(Order.class).test(hints)).isTrue();
    }

    @Test
    @DisplayName("OrderItem entity has reflection hints")
    void orderItemReflectionHintsRegistered() {
        RuntimeHints hints = buildHints();
        assertThat(RuntimeHintsPredicates.reflection().onType(OrderItem.class).test(hints)).isTrue();
    }

    @Test
    @DisplayName("OrderStatus enum has reflection hints")
    void orderStatusReflectionHintsRegistered() {
        RuntimeHints hints = buildHints();
        assertThat(RuntimeHintsPredicates.reflection().onType(OrderStatus.class).test(hints)).isTrue();
    }
}
