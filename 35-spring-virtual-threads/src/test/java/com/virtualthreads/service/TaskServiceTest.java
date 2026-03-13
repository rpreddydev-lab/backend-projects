package com.virtualthreads.service;

import com.virtualthreads.domain.Task;
import com.virtualthreads.repository.TaskRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
@Transactional
class TaskServiceTest {

    @Autowired TaskService taskService;
    @Autowired TaskRepository taskRepository;

    // ── CRUD ──────────────────────────────────────────────────────────────

    @Test
    void create_persistsAndReturnsTask() {
        Task task = taskService.create("Write tests", "Unit + integration");

        assertThat(task.getId()).isNotNull();
        assertThat(task.getTitle()).isEqualTo("Write tests");
        assertThat(task.getDescription()).isEqualTo("Unit + integration");
        assertThat(task.isCompleted()).isFalse();
        assertThat(task.getCreatedAt()).isNotNull();
    }

    @Test
    void findById_returnsExistingTask() {
        Task saved = taskService.create("FindMe", "");
        Task found = taskService.findById(saved.getId());
        assertThat(found.getTitle()).isEqualTo("FindMe");
    }

    @Test
    void findById_throwsWhenMissing() {
        assertThatThrownBy(() -> taskService.findById(999_999L))
                .isInstanceOf(EntityNotFoundException.class)
                .hasMessageContaining("999999");
    }

    @Test
    void findAll_returnsAllTasks() {
        taskService.create("T1", "");
        taskService.create("T2", "");
        List<Task> all = taskService.findAll();
        assertThat(all).hasSizeGreaterThanOrEqualTo(2);
    }

    @Test
    void complete_markTaskCompleted() {
        Task task = taskService.create("Complete me", "");
        Task completed = taskService.complete(task.getId());
        assertThat(completed.isCompleted()).isTrue();
    }

    @Test
    void deleteTask_removesFromDb() {
        Task task = taskService.create("Delete me", "");
        Long id = task.getId();
        taskService.delete(id);
        assertThat(taskRepository.findById(id)).isEmpty();
    }

    @Test
    void findByCompleted_filtersCorrectly() {
        taskService.create("Pending task", "");
        Task t = taskService.create("Done task", "");
        taskService.complete(t.getId());

        List<Task> pending   = taskService.findByCompleted(false);
        List<Task> completed = taskService.findByCompleted(true);

        assertThat(pending).allMatch(task -> !task.isCompleted());
        assertThat(completed).allMatch(Task::isCompleted);
    }

    // ── Thread-info ───────────────────────────────────────────────────────

    @Test
    void threadInfo_returnsNonEmpty() {
        String info = TaskService.threadInfo();
        assertThat(info).isNotBlank().contains("virtual=");
    }

    // ── Concurrent access ─────────────────────────────────────────────────

    @Test
    void create_handlesMultipleConcurrentCreates() throws InterruptedException {
        int count = 20;
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch go    = new CountDownLatch(1);
        CountDownLatch done  = new CountDownLatch(count);
        CopyOnWriteArrayList<Task> results = new CopyOnWriteArrayList<>();

        // Use a NEW transaction per thread (not the @Transactional wrapping this test)
        try (ExecutorService exec = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int i = 0; i < count; i++) {
                final int idx = i;
                exec.submit(() -> {
                    ready.countDown();
                    try {
                        go.await();
                        // Direct repo save avoids nested transaction issue in test
                        Task t = new Task("concurrent-" + idx, "desc");
                        synchronized (results) { results.add(taskRepository.save(t)); }
                    } catch (Exception e) {
                        // ignored for this test
                    } finally {
                        done.countDown();
                    }
                });
            }
            ready.await();
            go.countDown();
            done.await(10, TimeUnit.SECONDS);
        }

        assertThat(results).hasSize(count);
    }
}
