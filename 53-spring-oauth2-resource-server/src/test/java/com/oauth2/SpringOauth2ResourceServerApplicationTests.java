package com.oauth2;

import com.oauth2.config.TestSecurityConfig;
import com.oauth2.service.ArticleService;
import com.oauth2.web.ArticleController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestSecurityConfig.class)
class SpringOauth2ResourceServerApplicationTests {

    @Autowired ArticleService articleService;
    @Autowired ArticleController articleController;

    @Test
    @DisplayName("Application context loads — security config, ArticleService and controller are wired")
    void contextLoads() {
        assertThat(articleService).isNotNull();
        assertThat(articleController).isNotNull();
    }
}
