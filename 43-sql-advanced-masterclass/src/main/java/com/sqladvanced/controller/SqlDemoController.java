package com.sqladvanced.controller;

import com.sqladvanced.dto.*;
import com.sqladvanced.entity.Department;
import com.sqladvanced.entity.Employee;
import com.sqladvanced.entity.Product;
import com.sqladvanced.service.SqlDemoService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Slice;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * REST controller exposing all SQL advanced features:
 * window functions, CTEs, projections, pagination, Specification API.
 */
@RestController
@RequestMapping("/api/sql")
@RequiredArgsConstructor
public class SqlDemoController {

    private final SqlDemoService service;

    /* ------------------------------------------------------------------ */
    /* Department endpoints                                                */
    /* ------------------------------------------------------------------ */

    @GetMapping("/departments/salary-summary")
    public ResponseEntity<List<DepartmentSalaryDto>> deptSalarySummary() {
        return ResponseEntity.ok(service.getDepartmentSalarySummary());
    }

    @GetMapping("/departments/exceeding-salary")
    public ResponseEntity<List<Department>> deptsExceedingSalary(
            @RequestParam(defaultValue = "200000") BigDecimal threshold) {
        return ResponseEntity.ok(service.getDepartmentsExceedingSalary(threshold));
    }

    /* ------------------------------------------------------------------ */
    /* Employee endpoints                                                  */
    /* ------------------------------------------------------------------ */

    /** Interface projection — lightweight employee summaries */
    @GetMapping("/employees/summaries")
    public ResponseEntity<List<EmployeeSummary>> employeeSummaries(
            @RequestParam(required = false) Long deptId) {
        return ResponseEntity.ok(service.getEmployeeSummaries(deptId));
    }

    /** Employees earning above department average (subquery) */
    @GetMapping("/employees/above-avg-salary")
    public ResponseEntity<List<Map<String, Object>>> employeesAboveAvg() {
        var employees = service.getEmployeesAboveAverageSalary();
        return ResponseEntity.ok(employees.stream()
                .map(e -> {
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("id",         e.getId());
                    m.put("name",       e.getFullName());
                    m.put("salary",     e.getSalary());
                    m.put("department", e.getDepartment().getName());
                    return m;
                })
                .toList());
    }

    /** Leaf employees (no direct reports) */
    @GetMapping("/employees/leaf")
    public ResponseEntity<List<Map<String, Object>>> leafEmployees() {
        return ResponseEntity.ok(service.getLeafEmployees().stream()
                .map(e -> {
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("id",    e.getId());
                    m.put("name",  e.getFullName());
                    m.put("email", e.getEmail());
                    return m;
                })
                .toList());
    }

    /* ------------------------------------------------------------------ */
    /* Window function endpoints                                           */
    /* ------------------------------------------------------------------ */

    /** RANK / DENSE_RANK / AVG over salary within department */
    @GetMapping("/window/employee-rankings")
    public ResponseEntity<List<EmployeeRankDto>> employeeRankings() {
        return ResponseEntity.ok(service.getEmployeeRankings());
    }

    /** LAG / LEAD on salary history */
    @GetMapping("/window/salary-changes")
    public ResponseEntity<List<SalaryChangeDto>> salaryChanges() {
        return ResponseEntity.ok(service.getSalaryChanges());
    }

    /** Running total (cumulative SUM) of order amounts */
    @GetMapping("/window/running-totals")
    public ResponseEntity<List<RunningTotalDto>> runningTotals() {
        return ResponseEntity.ok(service.getRunningTotals());
    }

    /** NTILE price quartiles for products */
    @GetMapping("/window/price-ntile")
    public ResponseEntity<List<Map<String, Object>>> priceNtile() {
        return ResponseEntity.ok(service.getProductPriceNtile());
    }

    /* ------------------------------------------------------------------ */
    /* CTE endpoints                                                       */
    /* ------------------------------------------------------------------ */

    /** CTE — top 5 products by revenue */
    @GetMapping("/cte/top-products")
    public ResponseEntity<List<Map<String, Object>>> topProducts() {
        return ResponseEntity.ok(service.getTopProductsByRevenue());
    }

    /** CTE — customer lifetime value */
    @GetMapping("/cte/customer-ltv")
    public ResponseEntity<List<Map<String, Object>>> customerLtv() {
        return ResponseEntity.ok(service.getCustomerLifetimeValue());
    }

    /* ------------------------------------------------------------------ */
    /* Pagination: Page vs Slice                                          */
    /* ------------------------------------------------------------------ */

    @GetMapping("/pagination/employees")
    public ResponseEntity<Page<Map<String, Object>>> employeesPaged(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            @RequestParam(defaultValue = "0") BigDecimal minSalary) {
        return ResponseEntity.ok(service.getEmployeesPaged(page, size, minSalary)
                .map(e -> Map.of(
                        "id",     e.getId(),
                        "name",   e.getFullName(),
                        "salary", e.getSalary()
                )));
    }

    @GetMapping("/pagination/employees/slice")
    public ResponseEntity<Map<String, Object>> employeesSliced(
            @RequestParam Long deptId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        Slice<Employee> slice = service.getEmployeesSliced(deptId, page, size);
        return ResponseEntity.ok(Map.of(
                "content",  slice.getContent().stream().map(e -> Map.of("id", e.getId(), "name", e.getFullName())).toList(),
                "hasNext",  slice.hasNext(),
                "pageNum",  slice.getNumber(),
                "pageSize", slice.getSize()
        ));
    }

    @GetMapping("/pagination/products")
    public ResponseEntity<Page<Map<String, Object>>> productsPaged(
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size) {
        return ResponseEntity.ok(service.getProductsPaged(category, page, size)
                .map(p -> Map.of(
                        "id",       p.getId(),
                        "name",     p.getName(),
                        "category", p.getCategory(),
                        "price",    p.getPrice()
                )));
    }

    /* ------------------------------------------------------------------ */
    /* Specification API — dynamic search                                  */
    /* ------------------------------------------------------------------ */

    @GetMapping("/search/employees")
    public ResponseEntity<Page<Map<String, Object>>> searchEmployees(
            @RequestParam(required = false) Long deptId,
            @RequestParam(required = false) BigDecimal minSal,
            @RequestParam(required = false) BigDecimal maxSal,
            @RequestParam(required = false) String name,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(service.searchEmployees(deptId, minSal, maxSal, name, page, size)
                .map(e -> Map.of(
                        "id",         e.getId(),
                        "name",       e.getFullName(),
                        "salary",     e.getSalary(),
                        "department", e.getDepartment().getName()
                )));
    }

    /* ------------------------------------------------------------------ */
    /* Category stats — constructor expression                             */
    /* ------------------------------------------------------------------ */

    @GetMapping("/stats/categories")
    public ResponseEntity<List<CategoryStatsDto>> categoryStats() {
        return ResponseEntity.ok(service.getCategoryStats());
    }
}
