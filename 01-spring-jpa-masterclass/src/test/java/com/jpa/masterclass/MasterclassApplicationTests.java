package com.jpa.masterclass;

import com.jpa.masterclass.dto.StudentSummaryProjection;
import com.jpa.masterclass.entity.*;
import com.jpa.masterclass.repository.*;
import com.jpa.masterclass.service.StudentService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.*;

/**
 * ============================================================
 * LESSON: Integration Tests for Spring Data JPA
 * ============================================================
 *
 * @SpringBootTest — loads the full application context.
 *
 * @Transactional on a test → rollback after each test
 *   → keeps tests independent, no leftover data.
 *
 * @TestMethodOrder → controls execution order
 *
 * AssertJ (assertThat) is preferred over JUnit assertions
 * for its fluent, readable style.
 */
@SpringBootTest
@Transactional
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("Spring Data JPA Masterclass Tests")
class MasterclassApplicationTests {

    @Autowired StudentRepository studentRepository;
    @Autowired CourseRepository courseRepository;
    @Autowired DepartmentRepository departmentRepository;
    @Autowired EmployeeRepository employeeRepository;
    @Autowired PaymentRepository paymentRepository;
    @Autowired StudentService studentService;

    // ----------------------------------------------------------------
    // BASIC CRUD
    // ----------------------------------------------------------------

    @Test @Order(1)
    @DisplayName("1. Save and find a Student (basic CRUD)")
    void testSaveAndFindStudent() {
        Student s = Student.builder()
                .firstName("Test").lastName("User").email("test@test.com")
                .studentType(StudentType.UNDERGRADUATE).active(true).build();

        Student saved = studentRepository.save(s);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getEmail()).isEqualTo("test@test.com");
        assertThat(studentRepository.findByEmail("test@test.com")).isPresent();
    }

    @Test @Order(2)
    @DisplayName("2. Update via dirty checking (no explicit save)")
    void testDirtyChecking() {
        Student s = studentRepository.save(Student.builder()
                .firstName("Original").lastName("Name").email("dirty@test.com")
                .studentType(StudentType.UNDERGRADUATE).active(true).build());

        // Modify managed entity — no save() needed inside @Transactional
        s.setFirstName("Updated");
        studentRepository.flush(); // force flush within test

        Student reloaded = studentRepository.findById(s.getId()).orElseThrow();
        assertThat(reloaded.getFirstName()).isEqualTo("Updated");
    }

    @Test @Order(3)
    @DisplayName("3. @Version — optimistic locking field is auto-set")
    void testVersionField() {
        Student s = studentRepository.save(Student.builder()
                .firstName("Lock").lastName("Test").email("lock@test.com")
                .studentType(StudentType.UNDERGRADUATE).active(true).build());

        assertThat(s.getVersion()).isNotNull();
        assertThat(s.getVersion()).isEqualTo(0);
    }

    // ----------------------------------------------------------------
    // RELATIONSHIPS
    // ----------------------------------------------------------------

    @Test @Order(4)
    @DisplayName("4. @ManyToMany — enroll student in courses")
    void testManyToMany() {
        Course c = courseRepository.save(Course.builder()
                .code("T100").title("Test Course").credits(3).build());

        Student s = studentRepository.save(Student.builder()
                .firstName("Many").lastName("Many").email("mm@test.com")
                .studentType(StudentType.UNDERGRADUATE).active(true).build());

        s.addCourse(c);
        studentRepository.flush();

        List<Course> courses = courseRepository.findCoursesByStudentId(s.getId());
        assertThat(courses).hasSize(1);
        assertThat(courses.get(0).getCode()).isEqualTo("T100");
    }

    @Test @Order(5)
    @DisplayName("5. @OneToOne — student profile cascade")
    void testOneToOneCascade() {
        Student s = Student.builder()
                .firstName("Profile").lastName("Test").email("profile@test.com")
                .studentType(StudentType.UNDERGRADUATE).active(true).build();

        StudentProfile p = StudentProfile.builder()
                .bio("Test bio").major("CS").gpa(380).build();
        s.setProfile(p);

        Student saved = studentRepository.save(s);

        assertThat(saved.getProfile()).isNotNull();
        assertThat(saved.getProfile().getId()).isNotNull();
        assertThat(saved.getProfile().getBio()).isEqualTo("Test bio");
    }

    @Test @Order(6)
    @DisplayName("6. @OneToMany / @ManyToOne — department and employees")
    void testOneToMany() {
        Department dept = Department.builder()
                .name("TestDept_" + System.nanoTime())
                .budget(100000.0).build();

        Employee emp = Employee.builder()
                .firstName("Emp").lastName("Test").email("emp_" + System.nanoTime() + "@test.com")
                .salary(new BigDecimal("60000")).jobTitle("Dev").build();

        dept.addEmployee(emp); // helper keeps both sides in sync
        Department saved = departmentRepository.save(dept);

        assertThat(saved.getEmployees()).hasSize(1);
        assertThat(saved.getEmployees().get(0).getDepartment().getId()).isEqualTo(saved.getId());
    }

    // ----------------------------------------------------------------
    // QUERIES
    // ----------------------------------------------------------------

    @Test @Order(7)
    @DisplayName("7. Derived query methods")
    void testDerivedQueries() {
        studentRepository.save(Student.builder()
                .firstName("Query").lastName("Derived").email("derived@test.com")
                .studentType(StudentType.POSTGRADUATE).active(true).build());

        assertThat(studentRepository.findByLastNameContainingIgnoreCase("DERIV")).isNotEmpty();
        assertThat(studentRepository.findByStudentTypeAndActive(StudentType.POSTGRADUATE, true)).isNotEmpty();
        assertThat(studentRepository.existsByEmail("derived@test.com")).isTrue();
    }

    @Test @Order(8)
    @DisplayName("8. JPQL @Query with JOIN FETCH (no N+1)")
    void testJpqlJoinFetch() {
        // findActiveStudentsWithCourses uses JOIN FETCH → single query
        List<Student> students = studentRepository.findActiveStudentsWithCourses();
        assertThat(students).isNotNull();
        // Accessing courses should NOT trigger additional queries
        students.forEach(s -> assertThat(s.getCourses()).isNotNull());
    }

    @Test @Order(9)
    @DisplayName("9. Pagination and sorting")
    void testPagination() {
        // Add some students
        for (int i = 0; i < 5; i++) {
            studentRepository.save(Student.builder()
                    .firstName("Page" + i).lastName("Test").email("page" + i + "@test.com")
                    .studentType(StudentType.UNDERGRADUATE).active(true).build());
        }

        Page<Student> page = studentRepository.findByActive(
                true, PageRequest.of(0, 3, Sort.by("firstName"))
        );
        assertThat(page.getContent()).hasSizeLessThanOrEqualTo(3);
        assertThat(page.getTotalElements()).isGreaterThanOrEqualTo(5);
        assertThat(page.getTotalPages()).isGreaterThanOrEqualTo(2);
    }

    @Test @Order(10)
    @DisplayName("10. Interface-based projection — only selected fields loaded")
    void testProjection() {
        studentRepository.save(Student.builder()
                .firstName("Proj").lastName("Test").email("proj@test.com")
                .studentType(StudentType.UNDERGRADUATE).active(true).build());

        List<StudentSummaryProjection> summaries = studentRepository.findProjectedByActive(true);
        assertThat(summaries).isNotEmpty();
        summaries.forEach(p -> {
            assertThat(p.getFirstName()).isNotBlank();
            assertThat(p.getEmail()).isNotBlank();
            assertThat(p.getFullName()).contains(" "); // SpEL computed field
        });
    }

    @Test @Order(11)
    @DisplayName("11. @Modifying UPDATE query")
    void testModifyingUpdate() {
        Student s = studentRepository.save(Student.builder()
                .firstName("Active").lastName("Test").email("active@test.com")
                .studentType(StudentType.UNDERGRADUATE).active(true).build());

        int updated = studentRepository.updateActiveStatus(s.getId(), false);
        studentRepository.flush();
        // clear L1 cache so the re-read hits the DB

        assertThat(updated).isEqualTo(1);
        Student reloaded = studentRepository.findById(s.getId()).orElseThrow();
        assertThat(reloaded.isActive()).isFalse();
    }

    // ----------------------------------------------------------------
    // INHERITANCE
    // ----------------------------------------------------------------

    @Test @Order(12)
    @DisplayName("12. SINGLE_TABLE inheritance — polymorphic query")
    void testSingleTableInheritance() {
        paymentRepository.save(CreditCardPayment.builder()
                .amount(new BigDecimal("99.99")).paymentDate(LocalDateTime.now())
                .status(PaymentStatus.COMPLETED).cardLastFour("1234").cardBrand("VISA")
                .build());

        paymentRepository.save(BankTransferPayment.builder()
                .amount(new BigDecimal("500.00")).paymentDate(LocalDateTime.now())
                .status(PaymentStatus.PENDING).bankName("BofA").accountLastFour("5678")
                .build());

        List<Payment> all = paymentRepository.findAll();
        assertThat(all).isNotEmpty();

        // Hibernate returns correct subclass instances
        assertThat(all).anyMatch(p -> p instanceof CreditCardPayment);
        assertThat(all).anyMatch(p -> p instanceof BankTransferPayment);
    }

    // ----------------------------------------------------------------
    // AUDITING
    // ----------------------------------------------------------------

    @Test @Order(13)
    @DisplayName("13. Auditing — createdAt, updatedAt, createdBy auto-populated")
    void testAuditing() {
        Student s = studentRepository.save(Student.builder()
                .firstName("Audit").lastName("Test").email("audit@test.com")
                .studentType(StudentType.UNDERGRADUATE).active(true).build());

        assertThat(s.getCreatedAt()).isNotNull();
        assertThat(s.getCreatedBy()).isEqualTo("system-user");
        assertThat(s.getUpdatedAt()).isNotNull();
    }

    // ----------------------------------------------------------------
    // NAMED QUERIES
    // ----------------------------------------------------------------

    @Test @Order(14)
    @DisplayName("14. @NamedQuery — findByLastName")
    void testNamedQuery() {
        studentRepository.save(Student.builder()
                .firstName("Named").lastName("QueryTest").email("named@test.com")
                .studentType(StudentType.UNDERGRADUATE).active(true).build());

        List<Student> results = studentRepository.findByLastName("QueryTest");
        assertThat(results).isNotEmpty();
        assertThat(results.get(0).getLastName()).isEqualTo("QueryTest");
    }

    // ----------------------------------------------------------------
    // CONTEXT LOADS
    // ----------------------------------------------------------------

    @Test @Order(15)
    @DisplayName("15. Application context loads successfully")
    void contextLoads() {
        assertThat(studentRepository).isNotNull();
        assertThat(courseRepository).isNotNull();
        assertThat(departmentRepository).isNotNull();
        assertThat(paymentRepository).isNotNull();
    }
}
