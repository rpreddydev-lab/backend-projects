package com.jvmperformance.jvm;

import org.springframework.stereotype.Service;

import java.lang.management.ManagementFactory;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Provides a reference guide for common JVM flags and live JVM arguments.
 */
@Service
public class JvmFlagsService {

    /**
     * Returns the actual JVM arguments used to start this process.
     */
    public List<String> getActualJvmArgs() {
        return ManagementFactory.getRuntimeMXBean().getInputArguments();
    }

    /**
     * Returns a curated reference of important JVM tuning flags.
     */
    public Map<String, Object> getJvmFlagsReference() {
        Map<String, Object> ref = new LinkedHashMap<>();

        ref.put("gc_algorithms", Map.of(
            "-XX:+UseSerialGC",         "Single-threaded GC. Good for small heaps (<100 MB).",
            "-XX:+UseParallelGC",       "Throughput collector. Parallel young/old GC. Default in JDK 8.",
            "-XX:+UseG1GC",             "Garbage-First GC. Balanced pause-time and throughput. Default JDK 9+.",
            "-XX:+UseZGC",              "Z GC. Sub-millisecond pauses. JDK 15+ production-ready.",
            "-XX:+UseShenandoahGC",     "Shenandoah GC. Concurrent compaction. Low-latency workloads."
        ));

        ref.put("heap_sizing", Map.of(
            "-Xms512m",                 "Initial heap size.",
            "-Xmx2g",                   "Maximum heap size.",
            "-XX:NewRatio=2",           "Old Gen : Young Gen ratio (default 2 = Old is 2× Young).",
            "-XX:SurvivorRatio=8",      "Eden : Survivor ratio within Young Gen.",
            "-XX:MetaspaceSize=256m",   "Initial Metaspace size.",
            "-XX:MaxMetaspaceSize=512m","Max Metaspace size (unlimited by default — be careful)."
        ));

        ref.put("g1gc_tuning", Map.of(
            "-XX:MaxGCPauseMillis=200",     "Target max GC pause (default 200 ms).",
            "-XX:G1HeapRegionSize=4m",      "G1 region size (1–32 MB, power of 2).",
            "-XX:G1NewSizePercent=20",      "Min % of heap for Young Gen.",
            "-XX:G1MaxNewSizePercent=60",   "Max % of heap for Young Gen.",
            "-XX:ConcGCThreads=4",          "Concurrent GC thread count."
        ));

        ref.put("gc_logging", Map.of(
            "-Xlog:gc*:file=gc.log:time,uptime,level,tags", "JDK 9+ unified GC logging.",
            "-XX:+PrintGCDetails",           "(JDK 8) Verbose GC log.",
            "-XX:+PrintGCDateStamps",        "(JDK 8) Add timestamps to GC log.",
            "-XX:+HeapDumpOnOutOfMemoryError","Dump heap on OOME.",
            "-XX:HeapDumpPath=/tmp/heap.hprof","Path for heap dump file."
        ));

        ref.put("jit_compiler", Map.of(
            "-XX:+TieredCompilation",   "Enable tiered compilation (default). C1 → C2.",
            "-XX:CompileThreshold=10000","Method call count before JIT compilation.",
            "-XX:+OptimizeStringConcat","Optimise string concatenation.",
            "-XX:+UseStringDeduplication","G1-only: deduplicate identical String objects on heap.",
            "-server",                  "Use server JIT (C2 optimiser). Default on 64-bit JVMs."
        ));

        ref.put("virtual_threads_project_loom", Map.of(
            "--enable-preview",                         "Required for preview features.",
            "-Djdk.tracePinnedThreads=full",            "Log carrier thread pinning events.",
            "Thread.ofVirtual().start(runnable)",       "API to start a virtual thread.",
            "Executors.newVirtualThreadPerTaskExecutor","Executor backed by virtual threads."
        ));

        ref.put("diagnostics", Map.of(
            "-XX:+UnlockDiagnosticVMOptions","Enable diagnostic flags.",
            "-XX:+PrintCompilation",         "Print JIT compilation events.",
            "-XX:+LogCompilation",           "Write detailed JIT log to hotspot_pid.log.",
            "-XX:+PrintInlining",            "Show inlining decisions (needs DiagnosticVMOptions).",
            "-agentlib:jdwp=...",            "Enable JDWP debug agent for remote debugging."
        ));

        return ref;
    }

    /**
     * Returns current runtime info (uptime, class loading, OS info).
     */
    public Map<String, Object> getRuntimeInfo() {
        var rt   = ManagementFactory.getRuntimeMXBean();
        var cl   = ManagementFactory.getClassLoadingMXBean();
        var comp = ManagementFactory.getCompilationMXBean();
        var os   = ManagementFactory.getOperatingSystemMXBean();

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("vmName",              rt.getVmName());
        m.put("vmVersion",           rt.getVmVersion());
        m.put("vmVendor",            rt.getVmVendor());
        m.put("uptimeSec",           rt.getUptime() / 1000);
        m.put("startTimeEpochMs",    rt.getStartTime());
        m.put("loadedClasses",       cl.getLoadedClassCount());
        m.put("totalLoadedClasses",  cl.getTotalLoadedClassCount());
        m.put("unloadedClasses",     cl.getUnloadedClassCount());
        m.put("jitCompilerName",     comp != null ? comp.getName() : "n/a");
        m.put("os",                  os.getName() + " " + os.getVersion() + " " + os.getArch());
        m.put("availableProcessors", os.getAvailableProcessors());
        m.put("systemLoadAverage",   os.getSystemLoadAverage());
        return m;
    }
}
