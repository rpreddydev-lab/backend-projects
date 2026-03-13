package com.webflux;

import com.webflux.service.ProductService;
import com.webflux.web.ProductController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class SpringWebfluxMasterclassApplicationTests {

    @Autowired ProductService productService;
    @Autowired ProductController productController;

    @Test
    @DisplayName("Application context loads — reactive beans and R2DBC are wired")
    void contextLoads() {
        assertThat(productService).isNotNull();
        assertThat(productController).isNotNull();
    }
}
