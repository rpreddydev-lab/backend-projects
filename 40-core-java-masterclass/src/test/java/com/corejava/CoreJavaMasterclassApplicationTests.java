package com.corejava;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class CoreJavaMasterclassApplicationTests {

    @Autowired MockMvc mockMvc;

    @Test
    void contextLoads() {}

    // ------------------------------------------------------------------
    // Collections
    // ------------------------------------------------------------------
    @Test
    void collectionsDemo_returnsHashMapKeyPoints() throws Exception {
        mockMvc.perform(get("/api/demo/collections"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.topic").value("Collections Internals"))
               .andExpect(jsonPath("$.basicMap").exists())
               .andExpect(jsonPath("$.lruCache_afterEviction").exists())
               .andExpect(jsonPath("$.keyPoints", hasSize(greaterThan(0))));
    }

    // ------------------------------------------------------------------
    // Java 8
    // ------------------------------------------------------------------
    @Test
    void java8Demo_returnsStreamResults() throws Exception {
        mockMvc.perform(get("/api/demo/java8"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.topic").value("Java 8 Features"))
               .andExpect(jsonPath("$.optionalChain").isString())
               .andExpect(jsonPath("$.joined").isString())
               .andExpect(jsonPath("$.flatMapExample").isArray());
    }

    // ------------------------------------------------------------------
    // Java 21
    // ------------------------------------------------------------------
    @Test
    void java21Demo_returnsSealedAndRecordResults() throws Exception {
        mockMvc.perform(get("/api/demo/java21"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.topic").value("Java 9\u201321 Features"))
               .andExpect(jsonPath("$.record_person.name").value("Alice"))
               .andExpect(jsonPath("$.record_person.isAdult").value(true))
               .andExpect(jsonPath("$.sealedShape_circleArea").isNumber());
    }

    // ------------------------------------------------------------------
    // SOLID
    // ------------------------------------------------------------------
    @Test
    void solidDemo_returnsPrinciples() throws Exception {
        mockMvc.perform(get("/api/demo/solid"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.topic").value("SOLID Principles"))
               .andExpect(jsonPath("$.principles.S_SingleResponsibility").isString())
               .andExpect(jsonPath("$.springExamples.D").isString());
    }

    // ------------------------------------------------------------------
    // Concurrency
    // ------------------------------------------------------------------
    @Test
    void concurrencyDemo_atomicCounterIsCorrect() throws Exception {
        mockMvc.perform(get("/api/demo/concurrency"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.topic").value("Concurrency Primitives"))
               .andExpect(jsonPath("$.atomicCounter_after_100_increments").value(100))
               .andExpect(jsonPath("$.keyPoints", hasSize(greaterThan(0))));
    }

    // ------------------------------------------------------------------
    // JVM
    // ------------------------------------------------------------------
    @Test
    void jvmDemo_stringPoolBehavior() throws Exception {
        mockMvc.perform(get("/api/demo/jvm"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.topic").value("JVM Internals"))
               .andExpect(jsonPath("$.stringPool.literal_literal_==").value(true))
               .andExpect(jsonPath("$.stringPool.literal_new_==").value(false))
               .andExpect(jsonPath("$.stringPool.literal_new_equals").value(true));
    }

    // ------------------------------------------------------------------
    // Exceptions
    // ------------------------------------------------------------------
    @Test
    void exceptionsDemo_customExceptionDetails() throws Exception {
        mockMvc.perform(get("/api/demo/exceptions"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.topic").value("Exception Handling"))
               .andExpect(jsonPath("$.customException_userId").value(42))
               .andExpect(jsonPath("$.keyPoints", hasSize(greaterThan(0))));
    }

    // ------------------------------------------------------------------
    // Patterns
    // ------------------------------------------------------------------
    @Test
    void patternsDemo_builderAndStrategy() throws Exception {
        mockMvc.perform(get("/api/demo/patterns"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.topic").value("Design Patterns"))
               .andExpect(jsonPath("$.strategy_sortedNames[0]").value("Alice"))
               .andExpect(jsonPath("$.patterns.Singleton").isString());
    }

    // ------------------------------------------------------------------
    // All topics
    // ------------------------------------------------------------------
    @Test
    void allTopics_returnsSummary() throws Exception {
        mockMvc.perform(get("/api/demo/all"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.project").value(containsString("Core Java")))
               .andExpect(jsonPath("$.topics", hasSize(greaterThan(5))))
               .andExpect(jsonPath("$.interviewPriority.P0_mustKnow", hasSize(greaterThan(3))));
    }

    // ------------------------------------------------------------------
    // Actuator
    // ------------------------------------------------------------------
    @Test
    void actuatorHealth_isUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.status").value("UP"));
    }
}
