package com.jvmperformance.controller;

import com.jvmperformance.gc.GcMonitorService;
import com.jvmperformance.heap.HeapAnalysisService;
import com.jvmperformance.jvm.JvmFlagsService;
import com.jvmperformance.pool.ObjectPoolService;
import com.jvmperformance.thread.ThreadDumpService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/jvm")
@RequiredArgsConstructor
@Slf4j
public class JvmPerformanceController {

    private final GcMonitorService        gcMonitorService;
    private final HeapAnalysisService     heapAnalysisService;
    private final ThreadDumpService       threadDumpService;
    private final ObjectPoolService       objectPoolService;
    private final JvmFlagsService         jvmFlagsService;

    // -------------------------------------------------------------------------
    // GC endpoints
    // -------------------------------------------------------------------------

    @GetMapping("/gc/stats")
    public ResponseEntity<List<Map<String, Object>>> gcStats() {
        return ResponseEntity.ok(gcMonitorService.getGcStats());
    }

    @GetMapping("/gc/memory-pools")
    public ResponseEntity<List<Map<String, Object>>> memoryPools() {
        return ResponseEntity.ok(gcMonitorService.getMemoryPools());
    }

    @PostMapping("/gc/trigger")
    public ResponseEntity<String> triggerGc() {
        return ResponseEntity.ok(gcMonitorService.triggerGc());
    }

    // -------------------------------------------------------------------------
    // Heap endpoints
    // -------------------------------------------------------------------------

    @GetMapping("/heap/summary")
    public ResponseEntity<Map<String, Object>> heapSummary() {
        return ResponseEntity.ok(heapAnalysisService.getHeapSummary());
    }

    @PostMapping("/heap/allocate")
    public ResponseEntity<Map<String, Object>> allocate(
            @RequestParam(defaultValue = "1000") int count,
            @RequestParam(defaultValue = "1")    int sizeKb) {
        return ResponseEntity.ok(heapAnalysisService.allocateShortLived(count, sizeKb));
    }

    @GetMapping("/heap/string-bench")
    public ResponseEntity<Map<String, Object>> stringBench(
            @RequestParam(defaultValue = "500") int iterations) {
        return ResponseEntity.ok(heapAnalysisService.benchmarkStringBuilding(iterations));
    }

    @GetMapping("/heap/integer-cache")
    public ResponseEntity<Map<String, Object>> integerCache() {
        return ResponseEntity.ok(heapAnalysisService.integerCacheDemo());
    }

    // -------------------------------------------------------------------------
    // Thread endpoints
    // -------------------------------------------------------------------------

    @GetMapping("/threads/summary")
    public ResponseEntity<Map<String, Object>> threadSummary() {
        return ResponseEntity.ok(threadDumpService.getThreadSummary());
    }

    @GetMapping("/threads/states")
    public ResponseEntity<Map<String, Long>> threadStates() {
        return ResponseEntity.ok(threadDumpService.getThreadStateBreakdown());
    }

    @GetMapping("/threads/dump")
    public ResponseEntity<List<Map<String, Object>>> threadDump() {
        return ResponseEntity.ok(threadDumpService.getThreadDump());
    }

    @GetMapping("/threads/deadlock-check")
    public ResponseEntity<Map<String, Object>> deadlockCheck() {
        return ResponseEntity.ok(threadDumpService.detectDeadlocks());
    }

    @PostMapping("/threads/deadlock-demo")
    public ResponseEntity<Map<String, Object>> deadlockDemo() throws InterruptedException {
        return ResponseEntity.ok(threadDumpService.simulateAndDetectDeadlock());
    }

    // -------------------------------------------------------------------------
    // Object pool endpoints
    // -------------------------------------------------------------------------

    @GetMapping("/pool/bench")
    public ResponseEntity<Map<String, Object>> poolBench(
            @RequestParam(defaultValue = "1000") int iterations) {
        return ResponseEntity.ok(objectPoolService.benchmarkPooledVsNew(iterations));
    }

    @GetMapping("/pool/string-intern")
    public ResponseEntity<Map<String, Object>> stringIntern() {
        return ResponseEntity.ok(objectPoolService.stringInternDemo());
    }

    // -------------------------------------------------------------------------
    // JVM info endpoints
    // -------------------------------------------------------------------------

    @GetMapping("/flags")
    public ResponseEntity<Map<String, Object>> jvmFlags() {
        return ResponseEntity.ok(jvmFlagsService.getJvmFlagsReference());
    }

    @GetMapping("/flags/actual")
    public ResponseEntity<List<String>> actualFlags() {
        return ResponseEntity.ok(jvmFlagsService.getActualJvmArgs());
    }

    @GetMapping("/runtime")
    public ResponseEntity<Map<String, Object>> runtimeInfo() {
        return ResponseEntity.ok(jvmFlagsService.getRuntimeInfo());
    }
}
