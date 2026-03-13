package com.virtualthreads.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualthreads.domain.Task;
import com.virtualthreads.service.TaskService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TaskController.class)
class TaskControllerTest {

    @Autowired MockMvc    mockMvc;
    @Autowired ObjectMapper mapper;

    @MockBean TaskService taskService;

    private Task sampleTask(Long id, String title) {
        Task t = new Task(title, "desc");
        // set id reflectively-free: use the constructor path via service
        return t;
    }

    // ── GET /api/tasks ────────────────────────────────────────────────────

    @Test
    void findAll_returnsOk() throws Exception {
        given(taskService.findAll()).willReturn(List.of());

        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    void findAll_returnsTaskList() throws Exception {
        Task t = new Task("My Task", "desc");
        given(taskService.findAll()).willReturn(List.of(t));

        mockMvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("My Task"));
    }

    // ── GET /api/tasks/{id} ───────────────────────────────────────────────

    @Test
    void findById_returnsTask() throws Exception {
        Task t = new Task("Found", "desc");
        given(taskService.findById(1L)).willReturn(t);

        mockMvc.perform(get("/api/tasks/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Found"));
    }

    @Test
    void findById_notFound_returns404() throws Exception {
        given(taskService.findById(99L)).willThrow(new EntityNotFoundException("Task not found: 99"));

        mockMvc.perform(get("/api/tasks/99"))
                .andExpect(status().isNotFound());
    }

    // ── GET /api/tasks/completed/{completed} ─────────────────────────────

    @Test
    void findByCompleted_false_returnsPending() throws Exception {
        given(taskService.findByCompleted(false)).willReturn(List.of());

        mockMvc.perform(get("/api/tasks/completed/false"))
                .andExpect(status().isOk());
    }

    @Test
    void findByCompleted_true_returnsCompleted() throws Exception {
        given(taskService.findByCompleted(true)).willReturn(List.of());

        mockMvc.perform(get("/api/tasks/completed/true"))
                .andExpect(status().isOk());
    }

    // ── POST /api/tasks ───────────────────────────────────────────────────

    @Test
    void create_returns201WithTask() throws Exception {
        Task created = new Task("New Task", "desc");
        given(taskService.create(eq("New Task"), eq("desc"))).willReturn(created);

        String body = mapper.writeValueAsString(Map.of("title", "New Task", "description", "desc"));

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("New Task"));
    }

    @Test
    void create_missingTitle_callsServiceWithNullTitle() throws Exception {
        given(taskService.create(isNull(), anyString()))
                .willThrow(new IllegalArgumentException("title is required"));

        String body = mapper.writeValueAsString(Map.of("description", "no title"));

        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());
    }

    // ── PUT /api/tasks/{id}/complete ──────────────────────────────────────

    @Test
    void complete_returnsCompletedTask() throws Exception {
        Task t = new Task("Done", "");
        t.setCompleted(true);
        given(taskService.complete(1L)).willReturn(t);

        mockMvc.perform(put("/api/tasks/1/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true));
    }

    @Test
    void complete_notFound_returns404() throws Exception {
        given(taskService.complete(99L)).willThrow(new EntityNotFoundException("Task not found: 99"));

        mockMvc.perform(put("/api/tasks/99/complete"))
                .andExpect(status().isNotFound());
    }

    // ── DELETE /api/tasks/{id} ────────────────────────────────────────────

    @Test
    void deleteTask_returns204() throws Exception {
        doNothing().when(taskService).delete(1L);

        mockMvc.perform(delete("/api/tasks/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    void deleteTask_notFound_returns404() throws Exception {
        doThrow(new EntityNotFoundException("Task not found: 99")).when(taskService).delete(99L);

        mockMvc.perform(delete("/api/tasks/99"))
                .andExpect(status().isNotFound());
    }

    // ── GET /api/tasks/thread-info ────────────────────────────────────────

    @Test
    void threadInfo_returnsThreadMetadata() throws Exception {
        mockMvc.perform(get("/api/tasks/thread-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").isString())
                .andExpect(jsonPath("$.virtual").isBoolean());
    }
}
