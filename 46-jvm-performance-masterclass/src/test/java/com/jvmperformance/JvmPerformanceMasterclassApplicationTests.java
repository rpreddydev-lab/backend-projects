package com.jvmperformance;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class JvmPerformanceMasterclassApplicationTests {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;

    // -------------------------------------------------------------------------
    // Context
    // -------------------------------------------------------------------------
    @Test
    void contextLoads() {}

    // -------------------------------------------------------------------------
    // GC endpoints
    // -------------------------------------------------------------------------
    @Test
    void gcStats_returnsList() throws Exception {
        mockMvc.perform(get("/api/jvm/gc/stats"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$", isA(java.util.List.class)));
    }

    @Test
    void memoryPools_returnsList() throws Exception {
        mockMvc.perform(get("/api/jvm/gc/memory-pools"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$", isA(java.util.List.class)));
    }

    @Test
    void triggerGc_returnsString() throws Exception {
        mockMvc.perform(post("/api/jvm/gc/trigger"))
               .andExpect(status().isOk())
               .andExpect(content().string(containsString("GC triggered")));
    }

    // -------------------------------------------------------------------------
    // Heap endpoints
    // -------------------------------------------------------------------------
    @Test
    void heapSummary_containsKeys() throws Exception {
        mockMvc.perform(get("/api/jvm/heap/summary"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.heap_used_mb").isNumber())
               .andExpect(jsonPath("$.heap_max_mb").isNumber())
               .andExpect(jsonPath("$.jvm_name").isString());
    }

    @Test
    void allocate_returnsStats() throws Exception {
        mockMvc.perform(post("/api/jvm/heap/allocate")
                       .param("count",  "100")
                       .param("sizeKb", "1"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.allocations").value(100))
               .andExpect(jsonPath("$.sizeKb").value(1))
               .andExpect(jsonPath("$.elapsedMs").isNumber());
    }

    @Test
    void stringBench_returnsSpeedup() throws Exception {
        mockMvc.perform(get("/api/jvm/heap/string-bench").param("iterations", "200"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.iterations").value(200))
               .andExpect(jsonPath("$.speedupFactor").isNumber());
    }

    @Test
    void integerCache_correctBehavior() throws Exception {
        mockMvc.perform(get("/api/jvm/heap/integer-cache"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.cached_100_same_reference").value(true))
               .andExpect(jsonPath("$.uncached_200_same_reference").value(false));
    }

    // -------------------------------------------------------------------------
    // Thread endpoints
    // -------------------------------------------------------------------------
    @Test
    void threadSummary_containsKeys() throws Exception {
        mockMvc.perform(get("/api/jvm/threads/summary"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.liveThreads").isNumber())
               .andExpect(jsonPath("$.daemonThreads").isNumber());
    }

    @Test
    void threadStates_hasRunnable() throws Exception {
        mockMvc.perform(get("/api/jvm/threads/states"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.RUNNABLE").isNumber());
    }

    @Test
    void threadDump_returnsList() throws Exception {
        mockMvc.perform(get("/api/jvm/threads/dump"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$", isA(java.util.List.class)))
               .andExpect(jsonPath("$[0].name").isString())
               .andExpect(jsonPath("$[0].state").isString());
    }

    @Test
    void deadlockCheck_noDeadlock() throws Exception {
        mockMvc.perform(get("/api/jvm/threads/deadlock-check"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.deadlockDetected").value(false));
    }

    // -------------------------------------------------------------------------
    // Object pool endpoints
    // -------------------------------------------------------------------------
    @Test
    void poolBench_returnsSpeedup() throws Exception {
        mockMvc.perform(get("/api/jvm/pool/bench").param("iterations", "500"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.iterations").value(500))
               .andExpect(jsonPath("$.poolingSpeedup").isNumber());
    }

    @Test
    void stringIntern_correctBehavior() throws Exception {
        mockMvc.perform(get("/api/jvm/pool/string-intern"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.s1_equals_s2").value(true))
               .andExpect(jsonPath("$.s1_ref_eq_s2").value(false))
               .andExpect(jsonPath("$.s3_ref_eq_s4").value(true));
    }

    // -------------------------------------------------------------------------
    // JVM flags endpoints
    // -------------------------------------------------------------------------
    @Test
    void jvmFlagsReference_containsCategories() throws Exception {
        mockMvc.perform(get("/api/jvm/flags"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.gc_algorithms").exists())
               .andExpect(jsonPath("$.heap_sizing").exists())
               .andExpect(jsonPath("$.diagnostics").exists());
    }

    @Test
    void actualJvmFlags_returnsList() throws Exception {
        mockMvc.perform(get("/api/jvm/flags/actual"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$", isA(java.util.List.class)));
    }

    @Test
    void runtimeInfo_containsKeys() throws Exception {
        mockMvc.perform(get("/api/jvm/runtime"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.vmName").isString())
               .andExpect(jsonPath("$.loadedClasses").isNumber())
               .andExpect(jsonPath("$.uptimeSec").isNumber());
    }
}
