package com.sqladvanced.repository;

import com.sqladvanced.dto.DepartmentSalaryDto;
import com.sqladvanced.entity.Department;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DepartmentRepository extends JpaRepository<Department, Long> {

    /** EntityGraph — eager-load employees to prevent N+1 */
    @EntityGraph(attributePaths = {"employees"})
    Optional<Department> findWithEmployeesById(Long id);

    /** Named native query via @NamedNativeQuery on entity */
    @Query(name = "Department.findTopSpenderDepts", nativeQuery = true)
    List<DepartmentSalaryDto> findDepartmentSalarySummary();

    /** JPQL — departments whose total employee salary > threshold */
    @Query("""
            SELECT d FROM Department d
            WHERE (SELECT SUM(e.salary) FROM Employee e WHERE e.department = d)
                  > :threshold
            ORDER BY d.name
            """)
    List<Department> findDepartmentsExceedingSalaryThreshold(java.math.BigDecimal threshold);
}
