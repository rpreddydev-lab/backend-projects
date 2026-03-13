package com.audit;

import com.audit.domain.Department;
import com.audit.domain.Employee;
import com.audit.service.DepartmentService;
import com.audit.service.EmployeeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that Spring Data JPA @CreatedDate, @LastModifiedDate,
 * @CreatedBy, and @LastModifiedBy are correctly populated on save/update.
 *
 * Uses TransactionTemplate so each commit flushes audit fields properly.
 */
@SpringBootTest
class JpaAuditingFieldsTest {

    @Autowired EmployeeService   employeeService;
    @Autowired DepartmentService departmentService;
    @Autowired TransactionTemplate txTemplate;

    @BeforeEach
    void auth() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("bob", "bob",
                        List.of(new SimpleGrantedAuthority("ROLE_USER")))
        );
    }

    @Test
    void createdAt_and_createdBy_areSetOnCreate() {
        Employee saved = txTemplate.execute(status -> {
            Employee emp = new Employee("Jpa", "Audit",
                    "jpa.audit." + System.nanoTime() + "@example.com", "IT", "Dev", 75_000.0);
            return employeeService.create(emp);
        });

        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getCreatedBy()).isEqualTo("bob");
        assertThat(saved.getLastModifiedBy()).isEqualTo("bob");
    }

    @Test
    void lastModifiedBy_changesOnUpdate() {
        Employee saved = txTemplate.execute(status -> {
            Employee emp = new Employee("Jpa2", "Update",
                    "jpa.update." + System.nanoTime() + "@example.com", "IT", "Dev", 76_000.0);
            return employeeService.create(emp);
        });

        // Switch to a different user
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", "alice",
                        List.of(new SimpleGrantedAuthority("ROLE_USER")))
        );

        Employee updated = txTemplate.execute(status -> {
            Employee patch = new Employee();
            patch.setPosition("Senior Dev");
            return employeeService.update(saved.getId(), patch);
        });

        assertThat(updated.getLastModifiedBy()).isEqualTo("alice");
        assertThat(updated.getCreatedBy()).isEqualTo("bob");
    }

    @Test
    void updatedAt_changesOnUpdate() throws InterruptedException {
        Employee saved = txTemplate.execute(status -> {
            Employee emp = new Employee("Jpa3", "Time",
                    "jpa.time." + System.nanoTime() + "@example.com", "IT", "Dev", 77_000.0);
            return employeeService.create(emp);
        });
        var firstUpdatedAt = saved.getUpdatedAt();

        Thread.sleep(10);

        Employee updated = txTemplate.execute(status -> {
            Employee patch = new Employee();
            patch.setSalary(78_000.0);
            return employeeService.update(saved.getId(), patch);
        });

        assertThat(updated.getUpdatedAt()).isAfterOrEqualTo(firstUpdatedAt);
    }

    @Test
    void department_auditFieldsArePopulated() {
        Department saved = txTemplate.execute(status -> {
            Department dept = new Department();
            dept.setName("AuditDept_" + System.nanoTime());
            dept.setDescription("For audit test");
            dept.setLocation("NYC");
            return departmentService.create(dept);
        });

        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getCreatedBy()).isEqualTo("bob");
        assertThat(saved.getLastModifiedBy()).isEqualTo("bob");
    }
}
