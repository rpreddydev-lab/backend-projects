package com.sqladvanced;

import com.sqladvanced.dto.*;
import com.sqladvanced.entity.*;
import com.sqladvanced.repository.*;
import com.sqladvanced.service.SqlDemoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Slice;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SqlAdvancedMasterclassApplicationTests {

    @Autowired private SqlDemoService sqlDemoService;
    @Autowired private EmployeeRepository employeeRepo;
    @Autowired private DepartmentRepository deptRepo;
    @Autowired private ProductRepository productRepo;
    @Autowired private OrderRepository orderRepo;

    @Test
    void contextLoads() {
        assertThat(sqlDemoService).isNotNull();
    }

    @Test
    void departmentSalarySummary_returnsAllDepts() {
        List<DepartmentSalaryDto> summary = sqlDemoService.getDepartmentSalarySummary();
        assertThat(summary).isNotEmpty();
        assertThat(summary).allSatisfy(dto -> {
            assertThat(dto.name()).isNotBlank();
            assertThat(dto.totalSalary()).isPositive();
            assertThat(dto.headcount()).isPositive();
        });
    }

    @Test
    void departmentsExceedingSalaryThreshold() {
        List<Department> depts = sqlDemoService.getDepartmentsExceedingSalary(new BigDecimal("200000"));
        assertThat(depts).isNotEmpty();
    }

    @Test
    void employeeSummaryProjection_returnsData() {
        List<EmployeeSummary> summaries = sqlDemoService.getEmployeeSummaries(null);
        assertThat(summaries).isNotEmpty();
        assertThat(summaries.get(0).getFirstName()).isNotBlank();
        assertThat(summaries.get(0).getDepartmentName()).isNotBlank();
    }

    @Test
    void employeeSummaryProjection_filteredByDept() {
        List<EmployeeSummary> summaries = sqlDemoService.getEmployeeSummaries(1L);
        assertThat(summaries).isNotEmpty();
        assertThat(summaries).allSatisfy(s ->
            assertThat(s.getDepartmentName()).isEqualTo("Engineering")
        );
    }

    @Test
    void windowFunction_employeeRankings() {
        List<EmployeeRankDto> rankings = sqlDemoService.getEmployeeRankings();
        assertThat(rankings).isNotEmpty();
        assertThat(rankings).allSatisfy(r -> assertThat(r.salaryRank()).isPositive());
        assertThat(rankings).allSatisfy(r -> assertThat(r.avgSalaryInDept()).isPositive());
    }

    @Test
    void windowFunction_salaryChanges_lagLead() {
        List<SalaryChangeDto> changes = sqlDemoService.getSalaryChanges();
        assertThat(changes).isNotEmpty();
        boolean hasHistory = changes.stream().anyMatch(c -> c.previousSalary() != null);
        assertThat(hasHistory).isTrue();
    }

    @Test
    void windowFunction_runningTotals() {
        List<RunningTotalDto> totals = sqlDemoService.getRunningTotals();
        assertThat(totals).isNotEmpty();
        BigDecimal prev = BigDecimal.ZERO;
        for (RunningTotalDto dto : totals) {
            assertThat(dto.runningTotal()).isGreaterThanOrEqualTo(prev);
            prev = dto.runningTotal();
        }
    }

    @Test
    void windowFunction_priceNtile_quartiles() {
        List<Map<String, Object>> ntile = sqlDemoService.getProductPriceNtile();
        assertThat(ntile).isNotEmpty();
        assertThat(ntile).allSatisfy(m -> {
            Long q = (Long) m.get("priceQuartile");
            assertThat(q).isBetween(1L, 4L);
        });
    }

    @Test
    void cte_topProductsByRevenue() {
        List<Map<String, Object>> top5 = sqlDemoService.getTopProductsByRevenue();
        assertThat(top5).isNotEmpty();
        assertThat(top5.size()).isLessThanOrEqualTo(5);
        assertThat(top5.get(0)).containsKey("totalRevenue");
    }

    @Test
    void cte_customerLifetimeValue() {
        List<Map<String, Object>> ltv = sqlDemoService.getCustomerLifetimeValue();
        assertThat(ltv).isNotEmpty();
        assertThat(ltv).allSatisfy(m -> {
            assertThat(((BigDecimal) m.get("lifetimeValue"))).isPositive();
        });
    }

    @Test
    void pagination_page_includesTotal() {
        Page<Employee> page = sqlDemoService.getEmployeesPaged(0, 5, BigDecimal.ZERO);
        assertThat(page.getTotalElements()).isGreaterThan(0);
        assertThat(page.getContent()).isNotEmpty();
        assertThat(page.getTotalPages()).isGreaterThan(0);
    }

    @Test
    void pagination_slice_hasNext() {
        Slice<Employee> slice = sqlDemoService.getEmployeesSliced(1L, 0, 2);
        assertThat(slice.getContent()).isNotEmpty();
    }

    @Test
    void specificationApi_filterBySalaryRange() {
        Page<Employee> result = sqlDemoService.searchEmployees(null, new BigDecimal("80000"), new BigDecimal("120000"), null, 0, 10);
        assertThat(result.getContent()).isNotEmpty();
        assertThat(result.getContent()).allSatisfy(e -> {
            assertThat(e.getSalary()).isBetween(new BigDecimal("80000"), new BigDecimal("120000"));
        });
    }

    @Test
    void specificationApi_filterByName() {
        Page<Employee> result = sqlDemoService.searchEmployees(null, null, null, "alice", 0, 10);
        assertThat(result.getContent()).isNotEmpty();
        assertThat(result.getContent().get(0).getFirstName()).isEqualToIgnoringCase("Alice");
    }

    @Test
    void categoryStats_constructorProjection() {
        List<CategoryStatsDto> stats = sqlDemoService.getCategoryStats();
        assertThat(stats).isNotEmpty();
        assertThat(stats).allSatisfy(s -> {
            assertThat(s.category()).isNotBlank();
            assertThat(s.productCount()).isPositive();
            assertThat(s.avgPrice()).isGreaterThan(0.0);
        });
    }

    @Test
    void employeesAboveAverageSalary_subquery() {
        List<Employee> result = sqlDemoService.getEmployeesAboveAverageSalary();
        assertThat(result).isNotEmpty();
    }

    @Test
    void leafEmployees_exists() {
        List<Employee> leaves = sqlDemoService.getLeafEmployees();
        assertThat(leaves).isNotEmpty();
    }
}
