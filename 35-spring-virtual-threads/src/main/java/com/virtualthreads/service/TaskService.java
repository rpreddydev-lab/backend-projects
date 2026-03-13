package com.virtualthreads.service;

import com.virtualthreads.domain.Task;
import com.virtualthreads.repository.TaskRepository;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Task service — demonstrates virtual-thread patterns:
 *
 * <ul>
 *   <li>Synchronous JPA operations (Tomcat request thread is a virtual thread)</li>
 *   <li>{@code @Async} on virtual-thread executor — fire-and-forget processing</li>
 *   <li>Simulated blocking I/O via {@link Thread#sleep} (safe on virtual threads)</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskService.class);

    private final TaskRepository repo;

    public TaskService(TaskRepository repo) { this.repo = repo; }

    public List<Task> findAll() { return repo.findAll(); }

    public List<Task> findByCompleted(boolean completed) {
        return repo.findByCompleted(completed);
    }

    public Task findById(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Task not found: " + id));
    }

    @Transactional
    public Task create(String title, String description) {
        Task task = new Task(title, description);
        return repo.save(task);
    }

    @Transactional
    public Task complete(Long id) {
        Task task = findById(id);
        task.setCompleted(true);
        return repo.save(task);
    }

    @Transactional
    public void delete(Long id) {
        if (!repo.existsById(id)) throw new EntityNotFoundException("Task not found: " + id);
        repo.deleteById(id);
    }

    /**
     * Async method that simulates blocking I/O work (e.g. calling an external API).
     *
     * Because the executor uses virtual threads, calling {@link Thread#sleep}
     * here does NOT block a carrier/platform thread — it merely parks the
     * virtual thread and yields the carrier thread to other work.
     *
     * {@code @Async("virtualThreadExecutor")} routes this to the configured
     * {@link com.virtualthreads.config.VirtualThreadConfig#virtualThreadExecutor()} bean.
     */
    @Async("virtualThreadExecutor")
    public CompletableFuture<Task> processAsync(Long id, int simulatedDelayMs) {
        log.info("[{}] processAsync start — thread: {}", id, threadInfo());
        try {
            // Blocking sleep — safe on virtual thread, parks the VT, frees the carrier
            Thread.sleep(simulatedDelayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        Task task = findById(id);
        task.setProcessingMs(simulatedDelayMs);
        log.info("[{}] processAsync done  — thread: {}", id, threadInfo());
        return CompletableFuture.completedFuture(task);
    }

    /** Returns a description of the current thread (virtual or platform). */
    public static String threadInfo() {
        Thread t = Thread.currentThread();
        return String.format("%s (virtual=%b)", t.getName(), t.isVirtual());
    }
}
