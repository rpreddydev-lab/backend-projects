package com.sqladvanced.specification;

import com.sqladvanced.entity.Employee;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Specification API — dynamic query composition.
 * All field names accessed via string literals (no static metamodel needed).
 */
public final class EmployeeSpecifications {

    private EmployeeSpecifications() {}

    /** Filter by department */
    public static Specification<Employee> inDepartment(Long deptId) {
        return (root, query, cb) ->
                deptId == null ? cb.conjunction() :
                        cb.equal(root.get("department").get("id"), deptId);
    }

    /** Salary range filter */
    public static Specification<Employee> salaryBetween(BigDecimal min, BigDecimal max) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (min != null) predicates.add(cb.greaterThanOrEqualTo(root.get("salary"), min));
            if (max != null) predicates.add(cb.lessThanOrEqualTo(root.get("salary"), max));
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    /** First or last name contains keyword */
    public static Specification<Employee> nameContains(String keyword) {
        return (root, query, cb) -> {
            if (keyword == null || keyword.isBlank()) return cb.conjunction();
            String pattern = "%" + keyword.toLowerCase() + "%";
            return cb.or(
                    cb.like(cb.lower(root.get("firstName")), pattern),
                    cb.like(cb.lower(root.get("lastName")), pattern)
            );
        };
    }

    /** Combine all filters */
    public static Specification<Employee> buildSpec(Long deptId, BigDecimal minSal, BigDecimal maxSal, String name) {
        return Specification
                .where(inDepartment(deptId))
                .and(salaryBetween(minSal, maxSal))
                .and(nameContains(name));
    }
}
