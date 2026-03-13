package com.jpa.masterclass.repository;

import com.jpa.masterclass.entity.Department;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * ============================================================
 * LESSON: Department Repository
 * ============================================================
 *
 * Demonstrates:
 * - findByName (derived query)
 * - JOIN FETCH employees (avoid N+1)
 * - Subquery in JPQL
 * - Aggregate functions (AVG, COUNT)
 */
public interface DepartmentRepository extends JpaRepository<Department, Long> {

    Optional<Department> findByName(String name);

    boolean existsByName(String name);

    // Load department WITH employees — avoids N+1 queries
    @Query("SELECT DISTINCT d FROM Department d LEFT JOIN FETCH d.employees WHERE d.id = :id")
    Optional<Department> findByIdWithEmployees(@Param("id") Long id);

    // Aggregate: departments with their employee count
    @Query("SELECT d.name, COUNT(e) FROM Department d LEFT JOIN d.employees e GROUP BY d.name")
    List<Object[]> findDepartmentEmployeeCounts();

    // Departments with above-average budget
    @Query("SELECT d FROM Department d WHERE d.budget > (SELECT AVG(d2.budget) FROM Department d2)")
    List<Department> findAboveAverageBudgetDepartments();
}
