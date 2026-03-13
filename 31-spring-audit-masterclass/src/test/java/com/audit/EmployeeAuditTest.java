package com.audit;

import com.audit.audit.AuditService;
import com.audit.audit.RevisionInfo;
import com.audit.domain.Employee;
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

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that Hibernate Envers correctly records ADD / MOD / DEL revisions.
 *
 * NOTE: Envers writes revision records on *transaction commit*.
 * We use TransactionTemplate so each step commits independently.
 */
@SpringBootTest
class EmployeeAuditTest {

    @Autowired EmployeeService   employeeService;
    @Autowired AuditService      auditService;
    @Autowired TransactionTemplate txTemplate;

    @BeforeEach
    void setSecurityContext() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("alice", "alice",
                        List.of(new SimpleGrantedAuthority("ROLE_USER")))
        );
    }

    private Employee createAndCommit(String email) {
        return txTemplate.execute(status -> {
            Employee emp = new Employee("Test", "User", email,
                    "Engineering", "Developer", 80_000.0);
            return employeeService.create(emp);
        });
    }

    @Test
    void createEmployee_producesOneAddRevision() {
        Employee saved = createAndCommit("add.rev." + System.nanoTime() + "@example.com");

        List<RevisionInfo<Employee>> history =
                auditService.getRevisions(Employee.class, saved.getId());

        assertThat(history).hasSize(1);
        assertThat(history.get(0).getRevisionType()).isEqualTo(RevisionType.ADD);
    }

    @Test
    void updateEmployee_producesAddThenModRevision() {
        Employee saved = createAndCommit("mod.rev." + System.nanoTime() + "@example.com");

        txTemplate.execute(status -> {
            Employee patch = new Employee();
            patch.setSalary(95_000.0);
            employeeService.update(saved.getId(), patch);
            return null;
        });

        List<RevisionInfo<Employee>> history =
                auditService.getRevisions(Employee.class, saved.getId());

        assertThat(history).hasSize(2);
        assertThat(history.get(0).getRevisionType()).isEqualTo(RevisionType.ADD);
        assertThat(history.get(1).getRevisionType()).isEqualTo(RevisionType.MOD);
    }

    @Test
    void deleteEmployee_producesThreeRevisions() {
        Employee saved = createAndCommit("del.rev." + System.nanoTime() + "@example.com");
        Long id = saved.getId();

        txTemplate.execute(status -> {
            Employee patch = new Employee();
            patch.setSalary(72_000.0);
            employeeService.update(id, patch);
            return null;
        });

        txTemplate.execute(status -> {
            employeeService.delete(id);
            return null;
        });

        List<RevisionInfo<Employee>> history =
                auditService.getRevisions(Employee.class, id);

        assertThat(history).hasSize(3);
        assertThat(history.get(2).getRevisionType()).isEqualTo(RevisionType.DEL);
    }

    @Test
    void revisionMetadata_capturesUsername() {
        Employee saved = createAndCommit("meta.rev." + System.nanoTime() + "@example.com");

        List<RevisionInfo<Employee>> history =
                auditService.getRevisions(Employee.class, saved.getId());

        assertThat(history).isNotEmpty();
        String recordedUser = history.get(0).getUsername();
        assertThat(recordedUser).isEqualTo("alice");
    }

    @Test
    void getEntityAtRevision_returnsCorrectState() {
        Employee saved = createAndCommit("state.rev." + System.nanoTime() + "@example.com");
        Long id = saved.getId();

        List<Number> revNumbers = auditService.getRevisionNumbers(Employee.class, id);
        assertThat(revNumbers).isNotEmpty();

        Employee atFirstRev = auditService.getEntityAtRevision(Employee.class, id, revNumbers.get(0));
        assertThat(atFirstRev.getSalary()).isEqualTo(80_000.0);

        txTemplate.execute(status -> {
            Employee patch = new Employee();
            patch.setSalary(65_000.0);
            employeeService.update(id, patch);
            return null;
        });

        List<RevisionInfo<Employee>> history = auditService.getRevisions(Employee.class, id);
        assertThat(history).hasSize(2);
        Employee latest = history.get(1).getEntity();
        assertThat(latest.getSalary()).isEqualTo(65_000.0);
    }

    @Test
    void countRevisions_returnsCorrectCount() {
        Employee saved = createAndCommit("count.rev." + System.nanoTime() + "@example.com");
        Long id = saved.getId();

        assertThat(auditService.countRevisions(Employee.class, id)).isEqualTo(1L);

        txTemplate.execute(status -> {
            Employee patch = new Employee();
            patch.setPosition("Senior Admin");
            employeeService.update(id, patch);
            return null;
        });

        assertThat(auditService.countRevisions(Employee.class, id)).isEqualTo(2L);
    }
}
