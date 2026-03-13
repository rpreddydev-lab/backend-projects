package com.sqladvanced.repository;

import com.sqladvanced.dto.EmployeeSummary;
import com.sqladvanced.entity.Employee;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface EmployeeRepository extends JpaRepository<Employee, Long>, JpaSpecificationExecutor<Employee> {

    /* ------------------------------------------------------------------ */
    /* Interface-based Projections                                         */
    /* ------------------------------------------------------------------ */

    /**
     * Interface projection: only fetches id, names, email, salary + dept name.
     * Spring generates a JOIN SELECT automatically.
     */
    @Query("""
            SELECT e.id          AS id,
                   e.firstName   AS firstName,
                   e.lastName    AS lastName,
                   e.email       AS email,
                   e.salary      AS salary,
                   d.name        AS departmentName
            FROM Employee e
            JOIN e.department d
            WHERE (:deptId IS NULL OR d.id = :deptId)
            ORDER BY e.salary DESC
            """)
    List<EmployeeSummary> findEmployeeSummaries(@Param("deptId") Long deptId);

    /* ------------------------------------------------------------------ */
    /* Named Query                                                         */
    /* ------------------------------------------------------------------ */

    /** @NamedQuery defined on Employee entity */
    List<Employee> findByDeptOrderedBySalary(@Param("deptId") Long deptId);

    /* ------------------------------------------------------------------ */
    /* Pagination: Page vs Slice                                           */
    /* ------------------------------------------------------------------ */

    /** Page — includes total count query */
    Page<Employee> findBySalaryGreaterThan(BigDecimal minSalary, Pageable pageable);

    /**
     * Slice — no count query, useful for "load more" UX.
     * Spring adds LIMIT+1 to detect hasNext.
     */
    Slice<Employee> findByDepartment_Id(Long deptId, Pageable pageable);

    /* ------------------------------------------------------------------ */
    /* Derived queries                                                     */
    /* ------------------------------------------------------------------ */

    List<Employee> findByDepartment_IdAndSalaryBetween(Long deptId, BigDecimal min, BigDecimal max);

    /* ------------------------------------------------------------------ */
    /* Custom JPQL — subquery / EXISTS                                     */
    /* ------------------------------------------------------------------ */

    /** Employees who earn more than the average of their own department */
    @Query("""
            SELECT e FROM Employee e
            WHERE e.salary > (
                SELECT AVG(e2.salary) FROM Employee e2
                WHERE e2.department = e.department
            )
            ORDER BY e.department.id, e.salary DESC
            """)
    List<Employee> findAboveAverageSalaryInDept();

    /** Employees who have NO direct reports */
    @Query("""
            SELECT e FROM Employee e
            WHERE NOT EXISTS (
                SELECT 1 FROM Employee sub WHERE sub.manager = e
            )
            """)
    List<Employee> findLeafEmployees();

    /* ------------------------------------------------------------------ */
    /* Native queries with window functions                                */
    /* ------------------------------------------------------------------ */

    /**
     * Window function: RANK and DENSE_RANK over salary within department.
     */
    @Query(value = """
            SELECT e.id,
                   CONCAT(e.first_name,' ',e.last_name) AS full_name,
                   d.name AS department,
                   e.salary,
                   RANK()       OVER (PARTITION BY e.department_id ORDER BY e.salary DESC) AS salary_rank,
                   DENSE_RANK() OVER (PARTITION BY e.department_id ORDER BY e.salary DESC) AS dense_rank,
                   AVG(e.salary) OVER (PARTITION BY e.department_id) AS avg_salary_in_dept
            FROM employees e
            JOIN departments d ON d.id = e.department_id
            ORDER BY d.name, salary_rank
            """, nativeQuery = true)
    List<Object[]> findEmployeeRankingsRaw();

    /**
     * LAG/LEAD: shows previous and next salary amounts in salary history.
     */
    @Query(value = """
            SELECT sh.employee_id,
                   CONCAT(e.first_name,' ',e.last_name) AS full_name,
                   sh.salary AS current_salary,
                   LAG(sh.salary)  OVER (PARTITION BY sh.employee_id ORDER BY sh.effective_date) AS previous_salary,
                   LEAD(sh.salary) OVER (PARTITION BY sh.employee_id ORDER BY sh.effective_date) AS next_salary,
                   sh.salary - COALESCE(LAG(sh.salary) OVER (PARTITION BY sh.employee_id ORDER BY sh.effective_date), sh.salary) AS change_amount,
                   sh.effective_date
            FROM salary_history sh
            JOIN employees e ON e.id = sh.employee_id
            ORDER BY sh.employee_id, sh.effective_date
            """, nativeQuery = true)
    List<Object[]> findSalaryChangesRaw();
}
