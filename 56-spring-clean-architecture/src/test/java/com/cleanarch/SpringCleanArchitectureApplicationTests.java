package com.cleanarch;

import com.cleanarch.application.CreateProductUseCase;
import com.cleanarch.application.UpdateProductUseCase;
import com.cleanarch.application.DeleteProductUseCase;
import com.cleanarch.application.GetProductUseCase;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class SpringCleanArchitectureApplicationTests {

    @Autowired CreateProductUseCase createUseCase;
    @Autowired UpdateProductUseCase updateUseCase;
    @Autowired DeleteProductUseCase deleteUseCase;
    @Autowired GetProductUseCase getUseCase;

    @Test
    @DisplayName("Application context loads — all use cases are wired without Spring in domain layer")
    void contextLoads() {
        assertThat(createUseCase).isNotNull();
        assertThat(updateUseCase).isNotNull();
        assertThat(deleteUseCase).isNotNull();
        assertThat(getUseCase).isNotNull();
    }
}
