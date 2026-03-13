package com.batchmaster.processor;

import com.batchmaster.domain.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path;
import jakarta.validation.Validator;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductValidatingProcessorTest {

    @Mock
    private Validator validator;

    @InjectMocks
    private ProductValidatingProcessor processor;

    private Product validProduct;

    @BeforeEach
    void setUp() {
        validProduct = new Product();
        validProduct.setSku("PRD-001");
        validProduct.setName("Laptop Pro");
        validProduct.setCategory("Electronics");
        validProduct.setPrice(BigDecimal.valueOf(999.99));
        validProduct.setCost(BigDecimal.valueOf(600.00));
        validProduct.setStockQuantity(50);
        validProduct.setStatus("ACTIVE");
    }

    @Test
    void process_validProduct_returnsProduct() throws Exception {
        when(validator.validate(any(Product.class))).thenReturn(Collections.emptySet());

        Product result = processor.process(validProduct);

        assertThat(result).isNotNull().isSameAs(validProduct);
        verify(validator, times(1)).validate(validProduct);
    }

    @Test
    void process_discontinuedProduct_returnsNull() throws Exception {
        validProduct.setStatus("DISCONTINUED");

        Product result = processor.process(validProduct);

        assertThat(result).isNull();
        verify(validator, never()).validate(any());
    }

    @Test
    void process_invalidProduct_throwsException() {
        @SuppressWarnings("unchecked")
        ConstraintViolation<Product> violation = mock(ConstraintViolation.class);
        Path path = mock(Path.class);
        when(path.toString()).thenReturn("price");
        when(violation.getPropertyPath()).thenReturn(path);
        when(violation.getMessage()).thenReturn("must be greater than or equal to 0.00");
        when(validator.validate(any(Product.class))).thenReturn(Set.of(violation));

        assertThatThrownBy(() -> processor.process(validProduct))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Product validation failed");
    }

    @Test
    void process_nullStatus_isValidated() throws Exception {
        validProduct.setStatus(null);
        when(validator.validate(any(Product.class))).thenReturn(Collections.emptySet());

        Product result = processor.process(validProduct);

        assertThat(result).isNotNull();
    }
}
