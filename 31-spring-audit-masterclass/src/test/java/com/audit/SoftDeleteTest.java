package com.audit;

import com.audit.audit.AuditService;
import com.audit.audit.RevisionInfo;
import com.audit.domain.Employee;
import com.audit.repository.EmployeeRepository;
import com.audit.service.EmployeeService;
import org.hibernate.envers.RevisionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Verifies soft-delete behaviour.
 * Uses TransactionTemplate so each operation is committed independently,
 * which is required for @Where filtering and Envers revisions to work correctly.
 */
@SpringBootTest
class SoftDeleteTest {

    @Autowired EmployeeService    employeeService;
    @Autowired EmployeeRepository employeeRepository;
    @Autowired AuditService       auditService;
    @Autowired TransactionTemplate txTemplate;

    @BeforeEach
    void auth() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("admin", "admin",
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN")))
        );
    }

    @Test
    void softDeletedEmployee_notReturnedByFindAll() {
        String email = "soft.del." + System.nanoTime() + "@example.com";
        Long id = txTemplate.execute(status -> {
            Employee emp = new Employee("Soft", "Delete", email, "IT", "Tester", 50_000.0);
            return employeeService.create(emp).getId();
        });

        txTemplate.execute(status -> { employeeService.delete(id); return null; });

        List<Employee> all = employeeService.findAll();
        assertThat(all).noneMatch(e -> e.getId().equals(id));
    }

    @Test
    void softDeletedEmployee_foundByIncludeDeleted() {
        String email = "soft.del2." + System.nanoTime() + "@example.com";
        Long id = txTemplate.execute(status -> {
            Employee emp = new Employee("Soft2", "DeleteY", email, "IT", "QA", 51_000.0);
            return employeeService.create(emp).getId();
        });

        txTemplate.execute(status -> { employeeService.delete(id); return null; });

        Optional<Employee> found = txTemplate.execute(status ->
                employeeRepository.findByIdIncludeDeleted(id));
        assertThat(found).isPresent();
        assertThat(found.get().isDeleted()).isTrue();
    }

    @Test
    void softDelete_createsDelRevisionInEnvers() {
        String email = "soft.del3." + System.nanoTime() + "@example.com";
        Long id = txTemplate.execute(status -> {
            Employee emp = new Employee("Soft3", "DeleteZ", email, "HR", "Recruiter", 52_000.0);
            return employeeService.create(emp).getId();
        });

        txTemplate.execute(status -> { employeeService.delete(id); return null; });

        List<RevisionInfo<Employee>> history = auditService.getRevisions(Employee.class, id);
        assertThat(history.size()).isGreaterThanOrEqualTo(2);
        RevisionInfo<Employee> last = history.get(history.size() - 1);
        assertThat(last.getRevisionType()).isEqualTo(RevisionType.DEL);
    }

    @Test
    void softDeletedEmployee_notFoundByFindById() {
        String email = "soft.hidden." + System.nanoTime() + "@example.com";
        Long id = txTemplate.execute(status -> {
            Employee emp = new Employee("Soft4", "Hidden", email, "Finance", "Analyst", 53_000.0);
            return employeeService.create(emp).getId();
        });

        txTemplate.execute(status -> { employeeService.delete(id); return null; });

        assertThrows(
                jakarta.persistence.EntityNotFoundException.class,
                () -> employeeService.findById(id)
        );
    }
}
