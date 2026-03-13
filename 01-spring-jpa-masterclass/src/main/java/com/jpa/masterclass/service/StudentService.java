package com.jpa.masterclass.service;

import com.jpa.masterclass.dto.StudentDto;
import com.jpa.masterclass.dto.StudentSummaryProjection;
import com.jpa.masterclass.entity.Address;
import com.jpa.masterclass.entity.Course;
import com.jpa.masterclass.entity.Student;
import com.jpa.masterclass.entity.StudentType;
import com.jpa.masterclass.exception.DuplicateResourceException;
import com.jpa.masterclass.exception.ResourceNotFoundException;
import com.jpa.masterclass.repository.CourseRepository;
import com.jpa.masterclass.repository.StudentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * ============================================================
 * LESSON: @Transactional — Full Coverage
 * ============================================================
 *
 * @Transactional wraps a method in a DB transaction.
 * If the method throws a RuntimeException, the transaction
 * is rolled back. Checked exceptions do NOT trigger rollback
 * by default — use rollbackFor = Exception.class to change this.
 *
 * --- PROPAGATION ---
 * Defines what happens when a transactional method calls another:
 *
 *   REQUIRED (default)
 *     → Join existing transaction; create new if none exists.
 *     → Most common — 95% of cases.
 *
 *   REQUIRES_NEW
 *     → ALWAYS create a new transaction.
 *     → Suspends the outer transaction.
 *     → Inner transaction commits/rolls back independently.
 *     → Use for: audit logging, notifications (must persist even if outer fails).
 *
 *   NESTED
 *     → Creates a savepoint within the outer transaction.
 *     → Inner can roll back to savepoint without rolling back outer.
 *     → Use for: partial failure scenarios.
 *
 *   SUPPORTS
 *     → Join existing if present; run non-transactionally if not.
 *     → Use for: read-only helpers that can work either way.
 *
 *   NOT_SUPPORTED
 *     → Suspend existing transaction; run without one.
 *
 *   MANDATORY
 *     → Must be called within an existing transaction; throw if not.
 *
 *   NEVER
 *     → Must NOT be called within a transaction; throw if one exists.
 *
 * --- ISOLATION ---
 * Controls visibility of changes made by concurrent transactions:
 *
 *   READ_UNCOMMITTED → can read dirty (uncommitted) data  ← most lenient
 *   READ_COMMITTED   → only read committed data            ← default in most DBs
 *   REPEATABLE_READ  → same read returns same result within tx
 *   SERIALIZABLE     → full isolation; transactions run as if serial ← strictest
 *
 * --- readOnly = true ---
 *   Hint to Hibernate: skip dirty checking on entity snapshots.
 *   → Improves performance for read-only methods.
 *   → Hibernate won't flush the session automatically.
 *
 * --- rollbackFor ---
 *   By default only RuntimeException triggers rollback.
 *   rollbackFor = Exception.class → rollback on any exception.
 *
 * ============================================================
 * LESSON: Entity Lifecycle
 * ============================================================
 *
 * JPA Entity States:
 *
 *   TRANSIENT  → new object, not managed by JPA, no id
 *   MANAGED    → associated with a persistence context (session)
 *              → changes auto-detected and synced on flush
 *   DETACHED   → was managed, but session closed/cleared
 *              → changes NOT auto-tracked
 *   REMOVED    → scheduled for deletion on next flush
 *
 * Inside a @Transactional method:
 *   - Objects returned by repository.find*() are MANAGED.
 *   - Modifying a MANAGED entity is enough — no need to call save()!
 *   - On commit, Hibernate flushes (runs UPDATE) automatically.
 *
 * Outside @Transactional:
 *   - Entities become DETACHED when the persistence context closes.
 *   - Must call save() explicitly to merge changes.
 */
@Service
@Transactional(readOnly = true) // Default: all methods read-only; override below
public class StudentService {

    private static final Logger log = LoggerFactory.getLogger(StudentService.class);

    private final StudentRepository studentRepository;
    private final CourseRepository courseRepository;

    public StudentService(StudentRepository studentRepository, CourseRepository courseRepository) {
        this.studentRepository = studentRepository;
        this.courseRepository = courseRepository;
    }

    // ----------------------------------------------------------------
    // CREATE
    // ----------------------------------------------------------------
    @Transactional // overrides class-level readOnly = true
    public StudentDto createStudent(Student student) {
        log.debug("Creating student with email: {}", student.getEmail());

        if (studentRepository.existsByEmail(student.getEmail())) {
            throw new DuplicateResourceException("Student", "email", student.getEmail());
        }

        Student saved = studentRepository.save(student);
        // After save(): saved is MANAGED, has generated id, audit fields populated
        log.debug("Created student id={}", saved.getId());
        return toDto(saved);
    }

    // ----------------------------------------------------------------
    // READ — various query techniques
    // ----------------------------------------------------------------
    public StudentDto findById(Long id) {
        Student student = studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student", id));
        return toDto(student);
    }

    public StudentDto findByEmail(String email) {
        return studentRepository.findByEmail(email)
                .map(this::toDto)
                .orElseThrow(() -> new ResourceNotFoundException("Student", "email", email));
    }

    public List<StudentDto> findAll() {
        return studentRepository.findAll().stream().map(this::toDto).toList();
    }

    public List<StudentDto> findActive() {
        // Uses @EntityGraph — loads students with courses in one query
        return studentRepository.findAllByActive(true).stream().map(this::toDto).toList();
    }

    // ----------------------------------------------------------------
    // PAGINATION AND SORTING
    // ----------------------------------------------------------------

    /**
     * LESSON: Pageable & Page<T>
     *
     * PageRequest.of(page, size, Sort) creates a Pageable.
     * Page<T> contains:
     *   - content         → List of items on this page
     *   - totalElements   → total count (separate COUNT query)
     *   - totalPages      → total / size
     *   - number          → current page (0-indexed)
     *   - first/last      → boolean flags
     *   - hasNext/hasPrev → navigation helpers
     */
    public Page<StudentDto> findAllPaged(int page, int size, String sortBy) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(sortBy).ascending());
        return studentRepository.findAll(pageable).map(this::toDto);
    }

    /**
     * LESSON: Multi-field Sort
     *
     * Sort.by(...) supports chaining for multiple fields.
     */
    public Page<StudentDto> findActiveStudentsPaged(int page, int size) {
        Pageable pageable = PageRequest.of(
            page, size,
            Sort.by(Sort.Order.asc("lastName"), Sort.Order.asc("firstName"))
        );
        return studentRepository.findByActive(true, pageable).map(this::toDto);
    }

    public Page<StudentDto> findByType(StudentType type, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("lastName"));
        return studentRepository.findByStudentType(type, pageable).map(this::toDto);
    }

    // ----------------------------------------------------------------
    // PROJECTION — return only summary fields
    // ----------------------------------------------------------------
    public List<StudentSummaryProjection> findActiveSummaries() {
        return studentRepository.findProjectedByActive(true);
    }

    // ----------------------------------------------------------------
    // UPDATE — demonstrates MANAGED entity auto-dirty-checking
    // ----------------------------------------------------------------

    /**
     * LESSON: Dirty Checking (Automatic Change Detection)
     *
     * Inside @Transactional:
     *   1. findById loads entity → it's now MANAGED
     *   2. We call setters on it → Hibernate records these changes
     *   3. At end of method, Hibernate auto-flushes → runs UPDATE SQL
     *   4. No explicit save() call needed!
     *
     * This is the JPA "Unit of Work" pattern.
     */
    @Transactional
    public StudentDto updateStudent(Long id, Student updates) {
        Student existing = studentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Student", id));

        // Check email uniqueness only if email is changing
        if (!existing.getEmail().equals(updates.getEmail())
                && studentRepository.existsByEmail(updates.getEmail())) {
            throw new DuplicateResourceException("Student", "email", updates.getEmail());
        }

        // Modify the MANAGED entity — no save() needed!
        existing.setFirstName(updates.getFirstName());
        existing.setLastName(updates.getLastName());
        existing.setEmail(updates.getEmail());
        existing.setStudentType(updates.getStudentType());
        if (updates.getAddress() != null) {
            existing.setAddress(updates.getAddress());
        }

        // Hibernate detects the changes and issues UPDATE on flush
        return toDto(existing);
    }

    @Transactional
    public void deactivateStudent(Long id) {
        // Uses @Modifying @Query — single UPDATE statement, no entity loading
        int updated = studentRepository.updateActiveStatus(id, false);
        if (updated == 0) {
            throw new ResourceNotFoundException("Student", id);
        }
    }

    // ----------------------------------------------------------------
    // DELETE
    // ----------------------------------------------------------------
    @Transactional
    public void deleteStudent(Long id) {
        if (!studentRepository.existsById(id)) {
            throw new ResourceNotFoundException("Student", id);
        }
        studentRepository.deleteById(id);
        // CASCADE: if orphanRemoval on courses side, join table rows cleaned up
    }

    @Transactional
    public int purgeInactiveStudents() {
        return studentRepository.deleteInactiveStudents();
    }

    // ----------------------------------------------------------------
    // RELATIONSHIP MANAGEMENT — enroll in course
    // ----------------------------------------------------------------

    /**
     * LESSON: Managing @ManyToMany associations
     *
     * Always use the helper methods (addCourse/removeCourse) on
     * the entity to keep BOTH sides of the bidirectional link in sync.
     *
     * Both student and course are MANAGED here (inside @Transactional),
     * so the join table row is inserted automatically on flush.
     */
    @Transactional
    public StudentDto enrollInCourse(Long studentId, Long courseId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student", studentId));
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course", courseId));

        student.addCourse(course); // syncs both sides
        // No save() needed — both entities are managed
        return toDto(student);
    }

    @Transactional
    public StudentDto dropCourse(Long studentId, Long courseId) {
        Student student = studentRepository.findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student", studentId));
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course", courseId));

        student.removeCourse(course);
        return toDto(student);
    }

    // ----------------------------------------------------------------
    // PROPAGATION DEMO
    // ----------------------------------------------------------------

    /**
     * LESSON: REQUIRES_NEW propagation
     *
     * The audit log save should succeed even if the outer transaction
     * fails. Using REQUIRES_NEW ensures it commits independently.
     *
     * Note: self-calls (this.logAction()) do NOT go through Spring's
     * proxy — you must inject the service or use a separate bean.
     * Here we demonstrate the concept inline.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logStudentAction(String action, Long studentId) {
        log.info("[AUDIT] action={} studentId={}", action, studentId);
        // In real app: save to an AuditLog entity
    }

    /**
     * LESSON: rollbackFor — rollback on checked exceptions too
     */
    @Transactional(rollbackFor = Exception.class)
    public StudentDto createStudentWithChecked(Student student) throws Exception {
        if (student.getEmail() == null) {
            throw new Exception("Email is required"); // would rollback with rollbackFor
        }
        return createStudent(student);
    }

    /**
     * LESSON: Isolation levels demo
     *
     * READ_COMMITTED: reads only committed data (avoids dirty reads).
     * Good for financial or sensitive read operations.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED, readOnly = true)
    public long countActiveStudents() {
        return studentRepository.countByActive(true);
    }

    // ----------------------------------------------------------------
    // ENTITY → DTO MAPPER
    // ----------------------------------------------------------------
    private StudentDto toDto(Student s) {
        Set<String> courseNames = s.getCourses() == null ? Set.of() :
            s.getCourses().stream().map(Course::getTitle).collect(Collectors.toSet());

        return StudentDto.builder()
                .id(s.getId())
                .firstName(s.getFirstName())
                .lastName(s.getLastName())
                .email(s.getEmail())
                .studentType(s.getStudentType())
                .active(s.isActive())
                .city(s.getAddress() != null ? s.getAddress().getCity() : null)
                .country(s.getAddress() != null ? s.getAddress().getCountry() : null)
                .courseNames(courseNames)
                .createdAt(s.getCreatedAt())
                .updatedAt(s.getUpdatedAt())
                .createdBy(s.getCreatedBy())
                .build();
    }
}
