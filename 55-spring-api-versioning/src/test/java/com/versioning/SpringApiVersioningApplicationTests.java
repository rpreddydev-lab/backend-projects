package com.versioning;

import com.versioning.service.ProductService;
import com.versioning.web.UrlVersioningController;
import com.versioning.web.HeaderVersioningController;
import com.versioning.web.ContentNegotiationVersioningController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class SpringApiVersioningApplicationTests {

    @Autowired ProductService productService;
    @Autowired UrlVersioningController urlController;
    @Autowired HeaderVersioningController headerController;
    @Autowired ContentNegotiationVersioningController contentController;

    @Test
    @DisplayName("Application context loads — all three versioning controllers are wired")
    void contextLoads() {
        assertThat(productService).isNotNull();
        assertThat(urlController).isNotNull();
        assertThat(headerController).isNotNull();
        assertThat(contentController).isNotNull();
    }
}
