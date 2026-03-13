package com.sqladvanced.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "departments")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
@NamedNativeQuery(
    name = "Department.findTopSpenderDepts",
    query = """
        SELECT d.id, d.name, d.budget,
               SUM(e.salary) AS total_salary,
               COUNT(e.id) AS headcount
        FROM departments d
        JOIN employees e ON e.department_id = d.id
        GROUP BY d.id, d.name, d.budget
        ORDER BY total_salary DESC
        """,
    resultSetMapping = "DeptSalaryMapping"
)
@SqlResultSetMapping(
    name = "DeptSalaryMapping",
    classes = @ConstructorResult(
        targetClass = com.sqladvanced.dto.DepartmentSalaryDto.class,
        columns = {
            @ColumnResult(name = "id",           type = Long.class),
            @ColumnResult(name = "name",         type = String.class),
            @ColumnResult(name = "budget",       type = BigDecimal.class),
            @ColumnResult(name = "total_salary", type = BigDecimal.class),
            @ColumnResult(name = "headcount",    type = Long.class)
        }
    )
)
public class Department {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal budget;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "department", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<Employee> employees = new ArrayList<>();
}
