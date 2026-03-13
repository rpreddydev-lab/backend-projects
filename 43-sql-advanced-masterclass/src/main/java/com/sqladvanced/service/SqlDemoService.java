package com.sqladvanced.service;

import com.sqladvanced.dto.*;
import com.sqladvanced.entity.Employee;
import com.sqladvanced.entity.Product;
import com.sqladvanced.repository.*;
import com.sqladvanced.specification.EmployeeSpecifications;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class SqlDemoService {

    private final EmployeeRepository employeeRepo;
    private final DepartmentRepository deptRepo;
    private final ProductRepository productRepo;
    private final OrderRepository orderRepo;

    /* ------------------------------------------------------------------ */
    /* Department queries                                                  */
    /* ------------------------------------------------------------------ */

    public List<DepartmentSalaryDto> getDepartmentSalarySummary() {
        return deptRepo.findDepartmentSalarySummary();
    }

    public List<com.sqladvanced.entity.Department> getDepartmentsExceedingSalary(BigDecimal threshold) {
        return deptRepo.findDepartmentsExceedingSalaryThreshold(threshold);
    }

    /* ------------------------------------------------------------------ */
    /* Employee projections & named queries                                */
    /* ------------------------------------------------------------------ */

    public List<EmployeeSummary> getEmployeeSummaries(Long deptId) {
        return employeeRepo.findEmployeeSummaries(deptId);
    }

    public List<Employee> getEmployeesAboveAverageSalary() {
        return employeeRepo.findAboveAverageSalaryInDept();
    }

    public List<Employee> getLeafEmployees() {
        return employeeRepo.findLeafEmployees();
    }

    /* ------------------------------------------------------------------ */
    /* Window functions                                                    */
    /* ------------------------------------------------------------------ */

    public List<EmployeeRankDto> getEmployeeRankings() {
        return employeeRepo.findEmployeeRankingsRaw().stream()
                .map(row -> new EmployeeRankDto(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        (String) row[2],
                        new BigDecimal(row[3].toString()),
                        ((Number) row[4]).longValue(),
                        ((Number) row[5]).longValue(),
                        new BigDecimal(row[6].toString())
                ))
                .toList();
    }

    public List<SalaryChangeDto> getSalaryChanges() {
        return employeeRepo.findSalaryChangesRaw().stream()
                .map(row -> new SalaryChangeDto(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        new BigDecimal(row[2].toString()),
                        row[3] == null ? null : new BigDecimal(row[3].toString()),
                        row[4] == null ? null : new BigDecimal(row[4].toString()),
                        new BigDecimal(row[5].toString()),
                        java.time.LocalDate.parse(row[6].toString())
                ))
                .toList();
    }

    public List<RunningTotalDto> getRunningTotals() {
        return productRepo.findRunningTotalsRaw().stream()
                .map(row -> new RunningTotalDto(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        (String) row[2],
                        new BigDecimal(row[3].toString()),
                        new BigDecimal(row[4].toString()),
                        ((Number) row[5]).longValue()
                ))
                .toList();
    }

    /* ------------------------------------------------------------------ */
    /* CTE queries                                                         */
    /* ------------------------------------------------------------------ */

    public List<Map<String, Object>> getTopProductsByRevenue() {
        return productRepo.findTopProductsByRevenueCTE().stream()
                .map(row -> {
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("id",           ((Number) row[0]).longValue());
                    m.put("name",         (String) row[1]);
                    m.put("category",     (String) row[2]);
                    m.put("totalRevenue", new BigDecimal(row[3].toString()));
                    m.put("orderCount",   ((Number) row[4]).longValue());
                    return m;
                })
                .toList();
    }

    public List<Map<String, Object>> getCustomerLifetimeValue() {
        return orderRepo.findCustomerLifetimeValueCTE().stream()
                .map(row -> {
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("customerId",    ((Number) row[0]).longValue());
                    m.put("orderCount",    ((Number) row[1]).longValue());
                    m.put("lifetimeValue", new BigDecimal(row[2].toString()));
                    m.put("avgOrderValue", new BigDecimal(row[3].toString()));
                    m.put("lastOrderDate", row[4].toString());
                    return m;
                })
                .toList();
    }

    /* ------------------------------------------------------------------ */
    /* Pagination: Page vs Slice                                          */
    /* ------------------------------------------------------------------ */

    public Page<Employee> getEmployeesPaged(int page, int size, BigDecimal minSalary) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("salary").descending());
        return employeeRepo.findBySalaryGreaterThan(minSalary, pageable);
    }

    public Slice<Employee> getEmployeesSliced(Long deptId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("lastName"));
        return employeeRepo.findByDepartment_Id(deptId, pageable);
    }

    public Page<Product> getProductsPaged(String category, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("price").ascending());
        if (category == null || category.isBlank()) {
            return productRepo.findAll(pageable);
        }
        return productRepo.findByCategory(category, pageable);
    }

    /* ------------------------------------------------------------------ */
    /* Specification API — dynamic filters                                 */
    /* ------------------------------------------------------------------ */

    public Page<Employee> searchEmployees(Long deptId, BigDecimal minSal, BigDecimal maxSal, String name, int page, int size) {
        var spec = EmployeeSpecifications.buildSpec(deptId, minSal, maxSal, name);
        Pageable pageable = PageRequest.of(page, size, Sort.by("salary").descending());
        return employeeRepo.findAll(spec, pageable);
    }

    /* ------------------------------------------------------------------ */
    /* Category stats — constructor expression projection                  */
    /* ------------------------------------------------------------------ */

    public List<CategoryStatsDto> getCategoryStats() {
        return productRepo.findCategoryStats();
    }

    /* ------------------------------------------------------------------ */
    /* NTILE / percentile bucketing                                        */
    /* ------------------------------------------------------------------ */

    public List<Map<String, Object>> getProductPriceNtile() {
        return productRepo.findProductPriceNtile().stream()
                .map(row -> {
                    Map<String, Object> m = new java.util.LinkedHashMap<>();
                    m.put("id",            ((Number) row[0]).longValue());
                    m.put("name",          (String) row[1]);
                    m.put("category",      (String) row[2]);
                    m.put("price",         new BigDecimal(row[3].toString()));
                    m.put("priceQuartile", ((Number) row[4]).longValue());
                    return m;
                })
                .toList();
    }
}
