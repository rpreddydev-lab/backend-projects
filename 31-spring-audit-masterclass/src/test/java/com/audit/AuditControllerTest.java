package com.audit;

import com.audit.api.dto.EmployeeRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for the REST controllers and audit endpoints.
 * NOTE: Not @Transactional — each HTTP request commits its own transaction,
 * which is required for Envers revisions to be visible in subsequent queries.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuditControllerTest {

    @Autowired MockMvc     mockMvc;
    @Autowired ObjectMapper objectMapper;

    // ─── Employee CRUD ───────────────────────────────────────────────────────

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void createEmployee_returns201() throws Exception {
        EmployeeRequest req = buildEmployeeRequest("ctrl.create");

        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").isNotEmpty())
                .andExpect(jsonPath("$.createdBy").value("alice"));
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void getEmployee_returns200() throws Exception {
        EmployeeRequest req = buildEmployeeRequest("ctrl.get");
        MvcResult result = mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        String location = result.getResponse().getHeader("Location");
        assertThat(location).isNotNull();

        mockMvc.perform(get(location))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").isNotEmpty());
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void deleteEmployee_returns204() throws Exception {
        EmployeeRequest req = buildEmployeeRequest("ctrl.del");
        MvcResult result = mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        String location = result.getResponse().getHeader("Location");

        mockMvc.perform(delete(location))
                .andExpect(status().isNoContent());
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void getEmployeeHistory_returnsRevisions() throws Exception {
        EmployeeRequest req = buildEmployeeRequest("ctrl.history");
        MvcResult created = mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        // Extract ID from Location header
        String location = created.getResponse().getHeader("Location");
        assertThat(location).isNotNull();
        String id = location.substring(location.lastIndexOf('/') + 1);

        mockMvc.perform(get("/api/audit/employees/{id}/history", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[0].revisionType").value("ADD"));
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void getEmployeeRevisionCount_returnsCount() throws Exception {
        EmployeeRequest req = buildEmployeeRequest("ctrl.count");
        MvcResult created = mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        String location = created.getResponse().getHeader("Location");
        assertThat(location).isNotNull();
        String id = location.substring(location.lastIndexOf('/') + 1);

        mockMvc.perform(get("/api/audit/employees/{id}/count", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revisionCount").value(greaterThanOrEqualTo(1)));
    }

    @Test
    void unauthenticatedRequest_returns401() throws Exception {
        mockMvc.perform(get("/api/employees"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(username = "alice", roles = "USER")
    void createEmployee_withInvalidRequest_returns400() throws Exception {
        EmployeeRequest req = new EmployeeRequest(); // missing required fields

        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void httpBasicAuth_works() throws Exception {
        EmployeeRequest req = buildEmployeeRequest("ctrl.basic");

        mockMvc.perform(post("/api/employees")
                        .with(httpBasic("alice", "alice"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());
    }

    // ─── Helper ──────────────────────────────────────────────────────────────

    private EmployeeRequest buildEmployeeRequest(String prefix) {
        EmployeeRequest req = new EmployeeRequest();
        req.setFirstName("Test");
        req.setLastName("User");
        req.setEmail(prefix + "." + System.nanoTime() + "@example.com");
        req.setDepartment("Engineering");
        req.setPosition("Developer");
        req.setSalary(80_000.0);
        req.setSkills(List.of("Java", "Spring"));
        return req;
    }
}
