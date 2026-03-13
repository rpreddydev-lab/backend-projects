package com.jpa.masterclass.repository;

import com.jpa.masterclass.dto.EmployeeDto;
import com.jpa.masterclass.entity.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * ============================================================
 * LESSON: Employee Repository
 * ============================================================
 *
 * Demonstrates:
 * - Class-based projection via DTO constructor query
 * - Range queries (salary BETWEEN)
 * - Bulk UPDATE
 * - Sorting with Pageable
 */
public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    Optional<Employee> findByEmail(String email);

    boolean existsByEmail(String email);

    List<Employee> findByDepartmentId(Long departmentId);

    Page<Employee> findByDepartmentId(Long departmentId, Pageable pageable);

    // Salary range query
    List<Employee> findBySalaryBetween(BigDecimal min, BigDecimal max);

    // ORDER BY salary DESC
    List<Employee> findByDepartmentIdOrderBySalaryDesc(Long departmentId);

    // ----------------------------------------------------------------
    // CLASS-BASED PROJECTION (DTO Constructor Query)
    // JPA calls the EmployeeDto(firstName, lastName, email, salary) constructor
    // Only selected fields fetched — efficient!
    // ----------------------------------------------------------------
    @Query("SELECT new com.jpa.masterclass.dto.EmployeeDto(e.firstName, e.lastName, e.email, e.salary) " +
           "FROM Employee e WHERE e.department.id = :deptId")
    List<EmployeeDto> findEmployeeDtosByDepartment(@Param("deptId") Long deptId);

    // JOIN with Department in JPQL
    @Query("SELECT e FROM Employee e JOIN FETCH e.department WHERE e.department.name = :deptName")
    List<Employee> findByDepartmentName(@Param("deptName") String deptName);

    // Average salary per department
    @Query("SELECT e.department.name, AVG(e.salary) FROM Employee e GROUP BY e.department.name")
    List<Object[]> avgSalaryPerDepartment();

    // Bulk salary raise
    @Modifying(clearAutomatically = true)
    @Query("UPDATE Employee e SET e.salary = e.salary * (1 + :raisePercent / 100.0) " +
           "WHERE e.department.id = :deptId")
    int giveRaiseByDepartment(@Param("deptId") Long deptId,
                               @Param("raisePercent") double raisePercent);
}
