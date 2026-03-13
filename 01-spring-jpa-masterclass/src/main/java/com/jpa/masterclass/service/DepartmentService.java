package com.jpa.masterclass.service;

import com.jpa.masterclass.dto.DepartmentRequest;
import com.jpa.masterclass.dto.EmployeeDto;
import com.jpa.masterclass.dto.EmployeeRequest;
import com.jpa.masterclass.entity.Department;
import com.jpa.masterclass.entity.Employee;
import com.jpa.masterclass.exception.DuplicateResourceException;
import com.jpa.masterclass.exception.ResourceNotFoundException;
import com.jpa.masterclass.repository.DepartmentRepository;
import com.jpa.masterclass.repository.EmployeeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * ============================================================
 * LESSON: Service layer for OneToMany / ManyToOne
 * ============================================================
 *
 * Demonstrates cascade behaviour:
 *   - Saving Department saves its Employees (CascadeType.ALL)
 *   - Deleting Department deletes its Employees (orphanRemoval)
 *   - Bulk UPDATE with @Modifying query
 */
@Service
@Transactional(readOnly = true)
public class DepartmentService {

    private static final Logger log = LoggerFactory.getLogger(DepartmentService.class);

    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;

    public DepartmentService(DepartmentRepository departmentRepository, EmployeeRepository employeeRepository) {
        this.departmentRepository = departmentRepository;
        this.employeeRepository = employeeRepository;
    }

    // ----------------------------------------------------------------
    // DEPARTMENTS
    // ----------------------------------------------------------------
    @Transactional
    public Department createDepartment(DepartmentRequest req) {
        if (departmentRepository.existsByName(req.getName())) {
            throw new DuplicateResourceException("Department", "name", req.getName());
        }
        Department dept = Department.builder()
                .name(req.getName())
                .description(req.getDescription())
                .budget(req.getBudget())
                .build();
        return departmentRepository.save(dept);
    }

    public Department findById(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department", id));
    }

    /**
     * LESSON: findByIdWithEmployees uses JOIN FETCH to load
     * the department AND all its employees in a single SQL query.
     *
     * Without JOIN FETCH:
     *   Query 1: SELECT * FROM departments WHERE id = ?
     *   Query 2: SELECT * FROM employees WHERE department_id = ?   ← lazy load
     *
     * With JOIN FETCH:
     *   Single query: SELECT d.*, e.* FROM departments d
     *                 LEFT JOIN employees e ON e.department_id = d.id
     *                 WHERE d.id = ?
     */
    public Department findByIdWithEmployees(Long id) {
        return departmentRepository.findByIdWithEmployees(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department", id));
    }

    public List<Department> findAll() {
        return departmentRepository.findAll(Sort.by("name"));
    }

    public List<Map<String, Object>> getDepartmentStats() {
        return departmentRepository.findDepartmentEmployeeCounts().stream()
                .map(row -> Map.of("department", row[0], "employeeCount", row[1]))
                .collect(Collectors.toList());
    }

    @Transactional
    public Department updateDepartment(Long id, DepartmentRequest req) {
        Department dept = departmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department", id));
        dept.setName(req.getName());
        dept.setDescription(req.getDescription());
        dept.setBudget(req.getBudget());
        return dept; // dirty checking handles the UPDATE
    }

    @Transactional
    public void deleteDepartment(Long id) {
        Department dept = departmentRepository.findByIdWithEmployees(id)
                .orElseThrow(() -> new ResourceNotFoundException("Department", id));
        // CascadeType.ALL + orphanRemoval → employees deleted too
        departmentRepository.delete(dept);
    }

    // ----------------------------------------------------------------
    // EMPLOYEES
    // ----------------------------------------------------------------
    @Transactional
    public Employee addEmployee(EmployeeRequest req) {
        if (employeeRepository.existsByEmail(req.getEmail())) {
            throw new DuplicateResourceException("Employee", "email", req.getEmail());
        }
        Department dept = departmentRepository.findById(req.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department", req.getDepartmentId()));

        Employee employee = Employee.builder()
                .firstName(req.getFirstName())
                .lastName(req.getLastName())
                .email(req.getEmail())
                .salary(req.getSalary())
                .hireDate(req.getHireDate())
                .jobTitle(req.getJobTitle())
                .build();

        // Use helper method to keep both sides in sync
        dept.addEmployee(employee);

        // Saving dept cascades to the new employee — no need to save employee separately
        departmentRepository.save(dept);
        return employee;
    }

    public List<Employee> getEmployeesByDepartment(Long deptId) {
        // Sorted by salary descending
        return employeeRepository.findByDepartmentIdOrderBySalaryDesc(deptId);
    }

    public Page<Employee> getEmployeesPaged(Long deptId, int page, int size) {
        return employeeRepository.findByDepartmentId(
            deptId, PageRequest.of(page, size, Sort.by("salary").descending())
        );
    }

    public List<EmployeeDto> getEmployeeDtosByDept(Long deptId) {
        // Class-based projection — only firstName, lastName, email, salary fetched
        return employeeRepository.findEmployeeDtosByDepartment(deptId);
    }

    public Map<String, Object> getAvgSalaryStats() {
        return employeeRepository.avgSalaryPerDepartment().stream()
                .collect(Collectors.toMap(
                    row -> (String) row[0],
                    row -> row[1]
                ));
    }

    /**
     * LESSON: Bulk UPDATE with @Modifying
     *
     * Instead of loading all employees + updating each one,
     * a single UPDATE SQL statement is issued.
     * Much more efficient for batch operations.
     */
    @Transactional
    public int giveRaise(Long deptId, double raisePercent) {
        departmentRepository.findById(deptId)
                .orElseThrow(() -> new ResourceNotFoundException("Department", deptId));
        return employeeRepository.giveRaiseByDepartment(deptId, raisePercent);
    }

    @Transactional
    public void removeEmployee(Long employeeId) {
        Employee emp = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee", employeeId));
        // Remove from dept's collection — orphanRemoval handles DELETE
        emp.getDepartment().removeEmployee(emp);
    }
}
