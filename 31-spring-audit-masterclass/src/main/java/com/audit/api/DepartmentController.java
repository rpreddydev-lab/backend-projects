package com.audit.api;

import com.audit.api.dto.DepartmentRequest;
import com.audit.api.dto.DepartmentResponse;
import com.audit.domain.Department;
import com.audit.service.DepartmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/departments")
public class DepartmentController {

    private final DepartmentService departmentService;

    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @GetMapping
    public List<DepartmentResponse> findAll() {
        return departmentService.findAll().stream()
                .map(DepartmentResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public DepartmentResponse findById(@PathVariable Long id) {
        return DepartmentResponse.from(departmentService.findById(id));
    }

    @PostMapping
    public ResponseEntity<DepartmentResponse> create(@Valid @RequestBody DepartmentRequest request) {
        Department saved = departmentService.create(toDepartment(request));
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(saved.getId())
                .toUri();
        return ResponseEntity.created(location).body(DepartmentResponse.from(saved));
    }

    @PutMapping("/{id}")
    public DepartmentResponse update(@PathVariable Long id,
                                     @Valid @RequestBody DepartmentRequest request) {
        return DepartmentResponse.from(departmentService.update(id, toDepartment(request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        departmentService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ─── Mapping helper ──────────────────────────────────────────────────────

    private Department toDepartment(DepartmentRequest req) {
        Department d = new Department();
        d.setName(req.getName());
        d.setDescription(req.getDescription());
        d.setLocation(req.getLocation());
        d.setActive(req.isActive());
        return d;
    }
}
