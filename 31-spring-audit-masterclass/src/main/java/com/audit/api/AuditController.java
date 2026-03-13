package com.audit.api;

import com.audit.api.dto.DepartmentResponse;
import com.audit.api.dto.EmployeeResponse;
import com.audit.api.dto.RevisionResponse;
import com.audit.audit.AuditService;
import com.audit.audit.RevisionInfo;
import com.audit.domain.CustomRevisionEntity;
import com.audit.domain.Department;
import com.audit.domain.Employee;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * AuditController — exposes Envers revision history over REST.
 *
 * Endpoints:
 *   GET /api/audit/employees/{id}/history          → all revisions for an employee
 *   GET /api/audit/employees/{id}/revisions/{rev}  → state of employee at given revision
 *   GET /api/audit/employees/{id}/count            → how many revisions exist
 *   GET /api/audit/departments/{id}/history        → all revisions for a department
 *   GET /api/audit/departments/{id}/revisions/{rev}→ state of department at revision
 *   GET /api/audit/revisions/{rev}                 → raw revision metadata (who/when)
 */
@RestController
@RequestMapping("/api/audit")
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    // ─── Employee audit endpoints ────────────────────────────────────────────

    @GetMapping("/employees/{id}/history")
    public List<RevisionResponse> getEmployeeHistory(@PathVariable Long id) {
        List<RevisionInfo<Employee>> revisions = auditService.getRevisions(Employee.class, id);
        return revisions.stream()
                .map(RevisionResponse::from)
                .toList();
    }

    @GetMapping("/employees/{id}/revisions/{rev}")
    public ResponseEntity<EmployeeResponse> getEmployeeAtRevision(
            @PathVariable Long id,
            @PathVariable int rev) {
        Employee entity = auditService.getEntityAtRevision(Employee.class, id, rev);
        if (entity == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(EmployeeResponse.from(entity));
    }

    @GetMapping("/employees/{id}/count")
    public Map<String, Long> countEmployeeRevisions(@PathVariable Long id) {
        long count = auditService.countRevisions(Employee.class, id);
        return Map.of("entityId", id, "revisionCount", count);
    }

    // ─── Department audit endpoints ──────────────────────────────────────────

    @GetMapping("/departments/{id}/history")
    public List<RevisionInfo<Department>> getDepartmentHistory(@PathVariable Long id) {
        return auditService.getRevisions(Department.class, id);
    }

    @GetMapping("/departments/{id}/revisions/{rev}")
    public ResponseEntity<DepartmentResponse> getDepartmentAtRevision(
            @PathVariable Long id,
            @PathVariable int rev) {
        Department entity = auditService.getEntityAtRevision(Department.class, id, rev);
        if (entity == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(DepartmentResponse.from(entity));
    }

    // ─── Generic revision metadata endpoint ──────────────────────────────────

    @GetMapping("/revisions/{rev}")
    public ResponseEntity<Map<String, Object>> getRevisionMetadata(@PathVariable int rev) {
        CustomRevisionEntity meta = auditService.getRevisionMetadata(rev);
        if (meta == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok(Map.of(
                "revisionNumber", meta.getId(),
                "timestamp",      meta.getTimestampAsInstant().toString(),
                "username",       meta.getUsername() != null ? meta.getUsername() : "unknown",
                "clientIp",       meta.getClientIp() != null ? meta.getClientIp() : "unknown"
        ));
    }
}
