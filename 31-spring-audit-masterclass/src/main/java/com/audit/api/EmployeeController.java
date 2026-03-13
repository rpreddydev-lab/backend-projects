package com.audit.api;

import com.audit.api.dto.EmployeeRequest;
import com.audit.api.dto.EmployeeResponse;
import com.audit.domain.Employee;
import com.audit.service.EmployeeService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/employees")
public class EmployeeController {

    private final EmployeeService employeeService;

    public EmployeeController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    @GetMapping
    public List<EmployeeResponse> findAll() {
        return employeeService.findAll().stream()
                .map(EmployeeResponse::from)
                .toList();
    }

    @GetMapping("/{id}")
    public EmployeeResponse findById(@PathVariable Long id) {
        return EmployeeResponse.from(employeeService.findById(id));
    }

    @GetMapping("/department/{department}")
    public List<EmployeeResponse> findByDepartment(@PathVariable String department) {
        return employeeService.findByDepartment(department).stream()
                .map(EmployeeResponse::from)
                .toList();
    }

    @PostMapping
    public ResponseEntity<EmployeeResponse> create(@Valid @RequestBody EmployeeRequest request) {
        Employee employee = toEmployee(request);
        Employee saved = employeeService.create(employee);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(saved.getId())
                .toUri();
        return ResponseEntity.created(location).body(EmployeeResponse.from(saved));
    }

    @PutMapping("/{id}")
    public EmployeeResponse update(@PathVariable Long id,
                                   @Valid @RequestBody EmployeeRequest request) {
        Employee patch = toEmployee(request);
        return EmployeeResponse.from(employeeService.update(id, patch));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        employeeService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // ─── Mapping helper ──────────────────────────────────────────────────────

    private Employee toEmployee(EmployeeRequest req) {
        Employee e = new Employee();
        e.setFirstName(req.getFirstName());
        e.setLastName(req.getLastName());
        e.setEmail(req.getEmail());
        e.setDepartment(req.getDepartment());
        e.setPosition(req.getPosition());
        e.setSalary(req.getSalary());
        if (req.getSkills() != null) e.setSkills(req.getSkills());
        return e;
    }
}
