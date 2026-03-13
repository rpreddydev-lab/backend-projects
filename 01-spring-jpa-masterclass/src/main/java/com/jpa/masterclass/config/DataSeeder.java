package com.jpa.masterclass.config;

import com.jpa.masterclass.entity.*;
import com.jpa.masterclass.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * ============================================================
 * LESSON: CommandLineRunner — Data Seeder
 * ============================================================
 *
 * CommandLineRunner.run() is called after the Spring context
 * starts. Perfect for seeding demo data.
 *
 * @Transactional here ensures all saves happen in one transaction.
 * Because we set ddl-auto=create-drop, the schema is recreated
 * on every startup and this data is always fresh.
 */
@Component
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final StudentRepository studentRepository;
    private final CourseRepository courseRepository;
    private final DepartmentRepository departmentRepository;
    private final EmployeeRepository employeeRepository;
    private final PaymentRepository paymentRepository;

    public DataSeeder(StudentRepository studentRepository, CourseRepository courseRepository,
                      DepartmentRepository departmentRepository, EmployeeRepository employeeRepository,
                      PaymentRepository paymentRepository) {
        this.studentRepository = studentRepository;
        this.courseRepository = courseRepository;
        this.departmentRepository = departmentRepository;
        this.employeeRepository = employeeRepository;
        this.paymentRepository = paymentRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        log.info("====== Seeding demo data ======");
        seedCourses();
        seedStudents();
        seedDepartmentsAndEmployees();
        seedPayments();
        log.info("====== Seeding complete ======");
    }

    private void seedCourses() {
        Course cs101 = courseRepository.save(Course.builder()
                .code("CS101").title("Intro to Computer Science").credits(3)
                .description("Fundamentals of computing, algorithms and problem solving.").build());

        Course db201 = courseRepository.save(Course.builder()
                .code("DB201").title("Database Systems").credits(4)
                .description("Relational databases, SQL, normalization, transactions.").build());

        Course java301 = courseRepository.save(Course.builder()
                .code("JAVA301").title("Advanced Java & Spring").credits(4)
                .description("Spring Boot, JPA, REST APIs, testing.").build());

        Course ml401 = courseRepository.save(Course.builder()
                .code("ML401").title("Machine Learning").credits(3)
                .description("Supervised, unsupervised learning, neural networks.").build());

        log.info("Seeded {} courses", courseRepository.count());
    }

    private void seedStudents() {
        Course cs101 = courseRepository.findByCode("CS101").orElseThrow();
        Course db201 = courseRepository.findByCode("DB201").orElseThrow();
        Course java301 = courseRepository.findByCode("JAVA301").orElseThrow();

        // Student 1 — with address and profile
        Student alice = Student.builder()
                .firstName("Alice").lastName("Johnson").email("alice@university.edu")
                .studentType(StudentType.UNDERGRADUATE).active(true)
                .address(Address.builder()
                        .street("123 Main St").city("Austin").state("TX")
                        .zipCode("78701").country("USA").build())
                .build();
        alice.addCourse(cs101);
        alice.addCourse(db201);
        alice = studentRepository.save(alice);

        // Attach profile — demonstrates @OneToOne cascade
        StudentProfile aliceProfile = StudentProfile.builder()
                .bio("Passionate about databases and distributed systems.")
                .githubUrl("https://github.com/alice").major("Computer Science")
                .gpa(385).build();
        alice.setProfile(aliceProfile);
        studentRepository.save(alice);

        // Student 2
        Student bob = Student.builder()
                .firstName("Bob").lastName("Smith").email("bob@university.edu")
                .studentType(StudentType.POSTGRADUATE).active(true)
                .address(Address.builder()
                        .street("456 Oak Ave").city("Seattle").state("WA")
                        .zipCode("98101").country("USA").build())
                .build();
        bob.addCourse(java301);
        bob.addCourse(db201);
        studentRepository.save(bob);

        // Student 3 — inactive, for bulk-delete demo
        Student charlie = Student.builder()
                .firstName("Charlie").lastName("Brown").email("charlie@university.edu")
                .studentType(StudentType.UNDERGRADUATE).active(false)
                .build();
        studentRepository.save(charlie);

        // Student 4
        Student diana = Student.builder()
                .firstName("Diana").lastName("Prince").email("diana@university.edu")
                .studentType(StudentType.PHD).active(true).build();
        diana.addCourse(cs101);
        diana.addCourse(java301);
        studentRepository.save(diana);

        log.info("Seeded {} students", studentRepository.count());
    }

    private void seedDepartmentsAndEmployees() {
        // Engineering department
        Department eng = Department.builder()
                .name("Engineering").description("Software & hardware engineering")
                .budget(500000.0).build();
        departmentRepository.save(eng);

        Employee e1 = Employee.builder()
                .firstName("John").lastName("Doe").email("john.doe@company.com")
                .salary(new BigDecimal("95000")).hireDate(LocalDate.of(2020, 3, 15))
                .jobTitle("Senior Engineer").build();

        Employee e2 = Employee.builder()
                .firstName("Jane").lastName("Doe").email("jane.doe@company.com")
                .salary(new BigDecimal("85000")).hireDate(LocalDate.of(2021, 7, 1))
                .jobTitle("Software Engineer").build();

        eng.addEmployee(e1);
        eng.addEmployee(e2);
        departmentRepository.save(eng); // cascades to employees

        // HR department
        Department hr = Department.builder()
                .name("Human Resources").description("Talent, culture, operations")
                .budget(150000.0).build();
        departmentRepository.save(hr);

        Employee e3 = Employee.builder()
                .firstName("Sarah").lastName("Connor").email("sarah.connor@company.com")
                .salary(new BigDecimal("72000")).hireDate(LocalDate.of(2019, 1, 10))
                .jobTitle("HR Manager").build();
        hr.addEmployee(e3);
        departmentRepository.save(hr);

        log.info("Seeded {} departments, {} employees",
                departmentRepository.count(), employeeRepository.count());
    }

    private void seedPayments() {
        // Demonstrates SINGLE_TABLE inheritance
        paymentRepository.save(CreditCardPayment.builder()
                .amount(new BigDecimal("299.99"))
                .paymentDate(LocalDateTime.now().minusDays(5))
                .status(PaymentStatus.COMPLETED)
                .cardLastFour("4242").cardBrand("VISA").billingZip("78701")
                .build());

        paymentRepository.save(CreditCardPayment.builder()
                .amount(new BigDecimal("149.50"))
                .paymentDate(LocalDateTime.now().minusDays(2))
                .status(PaymentStatus.PENDING)
                .cardLastFour("5555").cardBrand("MASTERCARD").billingZip("98101")
                .build());

        paymentRepository.save(BankTransferPayment.builder()
                .amount(new BigDecimal("1500.00"))
                .paymentDate(LocalDateTime.now().minusDays(1))
                .status(PaymentStatus.COMPLETED)
                .bankName("Chase").accountLastFour("9876").routingNumber("021000021")
                .build());

        log.info("Seeded {} payments", paymentRepository.count());
    }
}
