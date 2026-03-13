package com.bootinternals;

import com.bootinternals.autoconfig.AppProperties;
import com.bootinternals.autoconfig.GreetingService;
import com.bootinternals.bpp.MonitoredMethodRegistry;
import com.bootinternals.bpp.TimingBeanPostProcessor;
import com.bootinternals.lifecycle.SmartLifecycleBean;
import com.bootinternals.service.ProductService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class SpringBootInternalsApplicationTests {

    @Autowired MockMvc mockMvc;
    @Autowired GreetingService greetingService;
    @Autowired ProductService productService;
    @Autowired AppProperties appProperties;
    @Autowired MonitoredMethodRegistry monitoredRegistry;
    @Autowired SmartLifecycleBean smartLifecycleBean;

    // ------------------------------------------------------------------
    // Context
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Application context loads with all beans wired")
    void contextLoads() {
        assertThat(greetingService).isNotNull();
        assertThat(productService).isNotNull();
        assertThat(appProperties).isNotNull();
    }

    // ------------------------------------------------------------------
    // Auto-configuration + @ConfigurationProperties
    // ------------------------------------------------------------------

    @Test
    @DisplayName("GreetingAutoConfiguration creates GreetingService from properties")
    void greetingServiceUsesProperties() {
        String result = greetingService.greet("World");
        assertThat(result).isEqualTo("Hello, World!");
    }

    @Test
    @DisplayName("AppProperties bound correctly from application.yml")
    void appPropertiesBound() {
        assertThat(appProperties.getName()).isEqualTo("spring-boot-internals");
        assertThat(appProperties.getMaxRetry()).isEqualTo(3);
        assertThat(appProperties.getGreeting().getPrefix()).isEqualTo("Hello");
    }

    // ------------------------------------------------------------------
    // MonitoredMethodRegistry BeanPostProcessor
    // ------------------------------------------------------------------

    @Test
    @DisplayName("MonitoredMethodRegistry finds @Monitored methods at startup")
    void monitoredMethodsRegistered() {
        assertThat(monitoredRegistry.getMonitoredMethods())
                .anyMatch(m -> m.contains("createProduct"))
                .anyMatch(m -> m.contains("findProduct"));
    }

    // ------------------------------------------------------------------
    // TimingBeanPostProcessor — proxy wraps ProductService
    // ------------------------------------------------------------------

    @Test
    @DisplayName("TimingBeanPostProcessor proxy records call counts")
    void timingBppRecordsCallCounts() {
        productService.createProduct("Gadget", 9.99);
        productService.createProduct("Widget", 4.99);
        productService.findProduct(1L);

        // The proxy stored counts under ClassName.methodName
        boolean hasCreateProduct = TimingBeanPostProcessor.CALL_COUNTS.keySet().stream()
                .anyMatch(k -> k.contains("createProduct"));
        assertThat(hasCreateProduct).isTrue();
    }

    // ------------------------------------------------------------------
    // SmartLifecycle
    // ------------------------------------------------------------------

    @Test
    @DisplayName("SmartLifecycleBean.isRunning() is true after context startup")
    void smartLifecycleIsRunning() {
        assertThat(smartLifecycleBean.isRunning()).isTrue();
        assertThat(smartLifecycleBean.getPhase()).isEqualTo(100);
    }

    // ------------------------------------------------------------------
    // REST endpoints via MockMvc
    // ------------------------------------------------------------------

    @Test
    @DisplayName("GET /api/internals returns index map")
    void getIndex() throws Exception {
        mockMvc.perform(get("/api/internals"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isMap());
    }

    @Test
    @DisplayName("GET /api/internals/greet/{name} returns greeting")
    void greetEndpoint() throws Exception {
        mockMvc.perform(get("/api/internals/greet/Alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.greeting").value("Hello, Alice!"));
    }

    @Test
    @DisplayName("POST /api/internals/product creates product")
    void createProductEndpoint() throws Exception {
        mockMvc.perform(post("/api/internals/product")
                        .param("name", "TestItem")
                        .param("price", "12.5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.product").value(org.hamcrest.Matchers.containsString("TestItem")));
    }

    @Test
    @DisplayName("GET /api/internals/error/not-found returns 404")
    void notFoundError() throws Exception {
        mockMvc.perform(get("/api/internals/error/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("GET /api/internals/error/bad-arg returns 400")
    void badArgError() throws Exception {
        mockMvc.perform(get("/api/internals/error/bad-arg"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("GET /api/internals/lifecycle returns SmartLifecycle status")
    void lifecycleEndpoint() throws Exception {
        mockMvc.perform(get("/api/internals/lifecycle"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.smartLifecycleRunning").value(true));
    }
}

