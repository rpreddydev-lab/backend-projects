package com.jpa.masterclass.controller;

import com.jpa.masterclass.dto.DepartmentRequest;
import com.jpa.masterclass.dto.EmployeeDto;
import com.jpa.masterclass.dto.EmployeeRequest;
import com.jpa.masterclass.entity.Department;
import com.jpa.masterclass.entity.Employee;
import com.jpa.masterclass.service.DepartmentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Departments & Employees — OneToMany/ManyToOne demo
 */
@RestController
@RequestMapping("/api/departments")
public class DepartmentController {

    private final DepartmentService departmentService;

    public DepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @PostMapping
    public ResponseEntity<Department> create(@Valid @RequestBody DepartmentRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(departmentService.createDepartment(req));
    }

    @GetMapping
    public List<Department> getAll() {
        return departmentService.findAll();
    }

    @GetMapping("/{id}")
    public Department getById(@PathVariable Long id) {
        return departmentService.findById(id);
    }

    @GetMapping("/{id}/with-employees")
    public Department getWithEmployees(@PathVariable Long id) {
        return departmentService.findByIdWithEmployees(id);
    }

    @GetMapping("/stats")
    public List<Map<String, Object>> getStats() {
        return departmentService.getDepartmentStats();
    }

    @PutMapping("/{id}")
    public Department update(@PathVariable Long id,
                             @Valid @RequestBody DepartmentRequest req) {
        return departmentService.updateDepartment(id, req);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        departmentService.deleteDepartment(id);
        return ResponseEntity.noContent().build();
    }

    // ---- Employees sub-resource ----

    @PostMapping("/employees")
    public ResponseEntity<Employee> addEmployee(@Valid @RequestBody EmployeeRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(departmentService.addEmployee(req));
    }

    @GetMapping("/{id}/employees")
    public List<Employee> getEmployees(@PathVariable Long id) {
        return departmentService.getEmployeesByDepartment(id);
    }

    @GetMapping("/{id}/employees/paged")
    public Page<Employee> getEmployeesPaged(
            @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        return departmentService.getEmployeesPaged(id, page, size);
    }

    @GetMapping("/{id}/employees/dto")
    public List<EmployeeDto> getEmployeeDtos(@PathVariable Long id) {
        return departmentService.getEmployeeDtosByDept(id);
    }

    @GetMapping("/employees/avg-salary")
    public Map<String, Object> avgSalary() {
        return departmentService.getAvgSalaryStats();
    }

    @PostMapping("/{id}/raise")
    public ResponseEntity<Integer> giveRaise(
            @PathVariable Long id,
            @RequestParam double percent) {
        return ResponseEntity.ok(departmentService.giveRaise(id, percent));
    }

    @DeleteMapping("/employees/{employeeId}")
    public ResponseEntity<Void> removeEmployee(@PathVariable Long employeeId) {
        departmentService.removeEmployee(employeeId);
        return ResponseEntity.noContent().build();
    }
}
