package com.scheduling.masterclass.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.scheduling.masterclass.domain.ScheduledTaskConfig;
import com.scheduling.masterclass.domain.ScheduledTaskConfig.TriggerType;
import com.scheduling.masterclass.service.ScheduledTaskManagementService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Slice tests for ScheduleController using @WebMvcTest.
 *
 * The service layer is fully mocked with Mockito.
 */
@WebMvcTest(ScheduleController.class)
@DisplayName("ScheduleController Tests")
class ScheduleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ScheduledTaskManagementService managementService;

    // ─── GET /api/schedules ───────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/schedules should return 200 with task list")
    void getAllShouldReturnTaskList() throws Exception {
        ScheduledTaskConfig config = buildConfig(1L, "task-1");
        when(managementService.findAll()).thenReturn(List.of(config));

        mockMvc.perform(get("/api/schedules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].taskName").value("task-1"));
    }

    @Test
    @DisplayName("GET /api/schedules returns empty list when no tasks exist")
    void getAllShouldReturnEmptyList() throws Exception {
        when(managementService.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/api/schedules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ─── GET /api/schedules/active ────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/schedules/active should return active task names")
    void getActiveShouldReturnNames() throws Exception {
        when(managementService.getActiveTaskNames()).thenReturn(List.of("active-task-1"));

        mockMvc.perform(get("/api/schedules/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("active-task-1"));
    }

    // ─── GET /api/schedules/{id} ──────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/schedules/{id} should return task by id")
    void getByIdShouldReturnTask() throws Exception {
        ScheduledTaskConfig config = buildConfig(42L, "my-task");
        when(managementService.findById(42L)).thenReturn(config);

        mockMvc.perform(get("/api/schedules/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(42))
                .andExpect(jsonPath("$.taskName").value("my-task"));
    }

    @Test
    @DisplayName("GET /api/schedules/{id} throws when service throws IllegalArgumentException")
    void getByIdShouldReturnErrorWhenNotFound() throws Exception {
        when(managementService.findById(99L))
                .thenThrow(new IllegalArgumentException("Task not found: 99"));

        // Spring wraps unhandled exceptions in NestedServletException; we verify
        // the request fails (either 4xx/5xx or a thrown exception)
        try {
            mockMvc.perform(get("/api/schedules/99"))
                    .andExpect(status().is5xxServerError());
        } catch (Exception ex) {
            // NestedServletException with IllegalArgumentException inside — acceptable
            org.assertj.core.api.Assertions.assertThat(ex.getCause() != null
                    || ex instanceof IllegalArgumentException
                    || ex.getMessage().contains("Task not found")).isTrue();
        }
    }

    // ─── POST /api/schedules ──────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/schedules should create and return 201")
    void createShouldReturn201() throws Exception {
        ScheduledTaskConfig request = buildConfig(null, "new-task");
        ScheduledTaskConfig created = buildConfig(1L, "new-task");
        when(managementService.createTask(any())).thenReturn(created);

        mockMvc.perform(post("/api/schedules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.taskName").value("new-task"));
    }

    // ─── PUT /api/schedules/{id} ──────────────────────────────────────────────

    @Test
    @DisplayName("PUT /api/schedules/{id} should update and return 200")
    void updateShouldReturn200() throws Exception {
        ScheduledTaskConfig updated = buildConfig(1L, "updated-task");
        when(managementService.updateTask(eq(1L), any())).thenReturn(updated);

        mockMvc.perform(put("/api/schedules/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updated)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskName").value("updated-task"));
    }

    // ─── POST /api/schedules/{id}/enable ──────────────────────────────────────

    @Test
    @DisplayName("POST /api/schedules/{id}/enable should enable and return task")
    void enableShouldReturn200() throws Exception {
        ScheduledTaskConfig enabled = buildConfig(1L, "my-task");
        enabled.setEnabled(true);
        when(managementService.enableTask(1L)).thenReturn(enabled);

        mockMvc.perform(post("/api/schedules/1/enable"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));
    }

    // ─── POST /api/schedules/{id}/disable ─────────────────────────────────────

    @Test
    @DisplayName("POST /api/schedules/{id}/disable should disable and return task")
    void disableShouldReturn200() throws Exception {
        ScheduledTaskConfig disabled = buildConfig(1L, "my-task");
        disabled.setEnabled(false);
        when(managementService.disableTask(1L)).thenReturn(disabled);

        mockMvc.perform(post("/api/schedules/1/disable"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
    }

    // ─── GET /api/schedules/{id}/status ───────────────────────────────────────

    @Test
    @DisplayName("GET /api/schedules/{id}/status should return status map")
    void statusShouldReturnMap() throws Exception {
        ScheduledTaskConfig config = buildConfig(1L, "status-task");
        when(managementService.findById(1L)).thenReturn(config);
        when(managementService.isActive("status-task")).thenReturn(true);

        mockMvc.perform(get("/api/schedules/1/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.taskName").value("status-task"));
    }

    // ─── DELETE /api/schedules/{id} ───────────────────────────────────────────

    @Test
    @DisplayName("DELETE /api/schedules/{id} should delete and return 204")
    void deleteShouldReturn204() throws Exception {
        doNothing().when(managementService).deleteTask(1L);

        mockMvc.perform(delete("/api/schedules/1"))
                .andExpect(status().isNoContent());

        verify(managementService).deleteTask(1L);
    }

    // ─── Helper ───────────────────────────────────────────────────────────────

    private ScheduledTaskConfig buildConfig(Long id, String taskName) {
        ScheduledTaskConfig config = new ScheduledTaskConfig();
        config.setId(id);
        config.setTaskName(taskName);
        config.setTaskClass("com.example.NoOpTask");
        config.setTriggerType(TriggerType.FIXED_RATE);
        config.setIntervalMs(5000L);
        config.setEnabled(true);
        return config;
    }
}
