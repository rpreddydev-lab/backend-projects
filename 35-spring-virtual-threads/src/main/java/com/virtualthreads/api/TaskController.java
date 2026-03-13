package com.virtualthreads.api;

import com.virtualthreads.domain.Task;
import com.virtualthreads.service.TaskService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * REST controller for {@link Task} CRUD operations.
 *
 * <p>All requests are handled on virtual threads because
 * {@code spring.threads.virtual.enabled=true} configures Tomcat to dispatch
 * every request to a new virtual thread automatically.</p>
 */
@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    /** List all tasks. */
    @GetMapping
    public List<Task> findAll() {
        return taskService.findAll();
    }

    /** Get a single task by id. */
    @GetMapping("/{id}")
    public Task findById(@PathVariable Long id) {
        return taskService.findById(id);
    }

    /** Get tasks filtered by completion state. */
    @GetMapping("/completed/{completed}")
    public List<Task> findByCompleted(@PathVariable boolean completed) {
        return taskService.findByCompleted(completed);
    }

    /**
     * Create a new task.
     *
     * @param body JSON with {@code title} (required) and {@code description} (optional)
     */
    @PostMapping
    public ResponseEntity<Task> create(@RequestBody Map<String, String> body) {
        String title       = body.get("title");
        String description = body.getOrDefault("description", "");
        Task created = taskService.create(title, description);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /** Mark a task as COMPLETED. */
    @PutMapping("/{id}/complete")
    public Task complete(@PathVariable Long id) {
        return taskService.complete(id);
    }

    /** Delete a task. Returns 204 No Content on success. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTask(@PathVariable Long id) {
        taskService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** Returns information about the thread serving this request. */
    @GetMapping("/thread-info")
    public Map<String, Object> threadInfo() {
        Thread t = Thread.currentThread();
        return Map.of(
                "name",    t.getName(),
                "virtual", t.isVirtual(),
                "id",      t.threadId(),
                "daemon",  t.isDaemon()
        );
    }
}
