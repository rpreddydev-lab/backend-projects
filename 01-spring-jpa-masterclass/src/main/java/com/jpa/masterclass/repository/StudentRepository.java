package com.jpa.masterclass.repository;

import com.jpa.masterclass.dto.StudentSummaryProjection;
import com.jpa.masterclass.entity.Student;
import com.jpa.masterclass.entity.StudentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * ============================================================
 * LESSON: Spring Data JPA Repositories
 * ============================================================
 *
 * Repository hierarchy:
 *
 *   Repository (marker)
 *     └── CrudRepository<T, ID>       → save, findById, findAll, delete, count
 *           └── PagingAndSortingRepository  → findAll(Pageable), findAll(Sort)
 *                 └── JpaRepository<T, ID>  → flush, saveAndFlush, deleteInBatch,
 *                                            findAll(Example), getById
 *
 * By extending JpaRepository you get ALL of the above for free.
 *
 * ============================================================
 * LESSON: Derived Query Methods (Method Name Queries)
 * ============================================================
 *
 * Spring Data parses method names and generates JPQL automatically.
 * Pattern: find[Distinct][Top/First N]By[Conditions][OrderBy]
 *
 * Keywords: And, Or, Between, LessThan, GreaterThan, Like,
 *           StartingWith, EndingWith, Containing, In, NotIn,
 *           IsNull, IsNotNull, True, False, OrderBy, Asc, Desc
 *
 * ============================================================
 * LESSON: @Query — Custom JPQL
 * ============================================================
 *
 * JPQL uses entity/field names (NOT table/column names).
 * SELECT s FROM Student s   ← "Student" is the entity class name
 * s.firstName               ← "firstName" is the Java field name
 *
 * ============================================================
 * LESSON: @Query — Native SQL
 * ============================================================
 *
 * nativeQuery = true → write raw SQL with table/column names.
 * Use when JPQL can't express the query or for DB-specific features.
 *
 * ============================================================
 * LESSON: @Modifying
 * ============================================================
 *
 * Required for UPDATE and DELETE @Query methods.
 * Must be combined with @Transactional (on service or repo method).
 * clearAutomatically = true → clears the first-level cache after
 *                             the operation (prevents stale reads).
 *
 * ============================================================
 * LESSON: @EntityGraph — Solving N+1 Problem
 * ============================================================
 *
 * By default, @ManyToMany is LAZY — accessing student.getCourses()
 * fires an extra query per student (N+1 problem).
 *
 * @EntityGraph forces a JOIN FETCH for the specified associations
 * in a single query, avoiding N+1.
 *
 * ============================================================
 * LESSON: @NamedQuery
 * ============================================================
 *
 * Defined on the entity class with @NamedQuery.
 * Referenced here by method name matching "EntityName.methodName".
 * Student.findByLastName → calls the @NamedQuery on Student.
 *
 * ============================================================
 * LESSON: Interface-based Projections
 * ============================================================
 *
 * Return a subset of fields without loading the whole entity.
 * Hibernate generates a SELECT with only the projected columns.
 */
public interface StudentRepository extends JpaRepository<Student, Long> {

    // ----------------------------------------------------------------
    // DERIVED QUERY METHODS (auto-generated from method name)
    // ----------------------------------------------------------------

    // SELECT * FROM students WHERE email = ?
    Optional<Student> findByEmail(String email);

    // SELECT * FROM students WHERE first_name = ? AND last_name = ?
    List<Student> findByFirstNameAndLastName(String firstName, String lastName);

    // SELECT * FROM students WHERE last_name LIKE '%?%'
    List<Student> findByLastNameContainingIgnoreCase(String lastName);

    // SELECT * FROM students WHERE student_type = ? AND active = ?
    List<Student> findByStudentTypeAndActive(StudentType type, boolean active);

    // SELECT COUNT(*) FROM students WHERE active = ?
    long countByActive(boolean active);

    // SELECT * FROM students WHERE active = ? ORDER BY last_name ASC
    List<Student> findByActiveOrderByLastNameAsc(boolean active);

    // Top 5 active students
    List<Student> findTop5ByActiveOrderByLastNameAsc(boolean active);

    // Exists check
    boolean existsByEmail(String email);

    // ----------------------------------------------------------------
    // DERIVED QUERY WITH PAGEABLE — returns Page<T>
    // Page<T> includes total count, total pages, current page info
    // Slice<T> is like Page<T> but skips the count query (faster)
    // ----------------------------------------------------------------
    Page<Student> findByActive(boolean active, Pageable pageable);

    Page<Student> findByStudentType(StudentType type, Pageable pageable);

    // ----------------------------------------------------------------
    // DERIVED QUERY WITH SORT — dynamic sorting
    // ----------------------------------------------------------------
    List<Student> findByActive(boolean active, Sort sort);

    // ----------------------------------------------------------------
    // NAMED QUERIES — defined on the Entity with @NamedQuery
    // Spring Data matches: EntitySimpleName.methodName
    // ----------------------------------------------------------------
    List<Student> findByLastName(@Param("lastName") String lastName);

    List<Student> findActiveStudents();

    // ----------------------------------------------------------------
    // @Query — JPQL (uses entity/field names, not table/column names)
    // ----------------------------------------------------------------

    @Query("SELECT s FROM Student s WHERE s.email = :email")
    Optional<Student> findByEmailJpql(@Param("email") String email);

    // JOIN FETCH — loads student WITH courses in one query (solves N+1)
    @Query("SELECT DISTINCT s FROM Student s LEFT JOIN FETCH s.courses WHERE s.active = true")
    List<Student> findActiveStudentsWithCourses();

    // JPQL with multiple conditions
    @Query("SELECT s FROM Student s WHERE s.studentType = :type AND s.active = :active")
    List<Student> findByTypeAndStatus(@Param("type") StudentType type,
                                      @Param("active") boolean active);

    // JPQL with Pageable
    @Query("SELECT s FROM Student s WHERE s.active = true ORDER BY s.lastName")
    Page<Student> findAllActivePageable(Pageable pageable);

    // Count query (needed when @Query + Pageable is used and the main query has JOIN FETCH)
    @Query(value = "SELECT s FROM Student s WHERE s.active = true",
           countQuery = "SELECT COUNT(s) FROM Student s WHERE s.active = true")
    Page<Student> findActiveWithCountQuery(Pageable pageable);

    // ----------------------------------------------------------------
    // @Query — Native SQL (nativeQuery = true, uses table/column names)
    // ----------------------------------------------------------------

    @Query(value = "SELECT * FROM students WHERE email = :email", nativeQuery = true)
    Optional<Student> findByEmailNative(@Param("email") String email);

    @Query(value = "SELECT * FROM students WHERE active = true ORDER BY last_name",
           countQuery = "SELECT COUNT(*) FROM students WHERE active = true",
           nativeQuery = true)
    Page<Student> findActiveStudentsNative(Pageable pageable);

    // ----------------------------------------------------------------
    // @Modifying + @Query — UPDATE / DELETE queries
    // ----------------------------------------------------------------

    @Modifying(clearAutomatically = true) // clear 1st-level cache after update
    @Query("UPDATE Student s SET s.active = :active WHERE s.id = :id")
    int updateActiveStatus(@Param("id") Long id, @Param("active") boolean active);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM Student s WHERE s.active = false")
    int deleteInactiveStudents();

    // ----------------------------------------------------------------
    // @EntityGraph — solves N+1 by eager-loading specified associations
    // ----------------------------------------------------------------

    @EntityGraph(attributePaths = {"courses"})
    List<Student> findAllByActive(boolean active);

    @EntityGraph(attributePaths = {"courses", "profile"})
    Optional<Student> findWithCoursesAndProfileById(Long id);

    // ----------------------------------------------------------------
    // INTERFACE-BASED PROJECTION — returns only selected fields
    // Spring Data generates: SELECT first_name, last_name, email FROM students
    // ----------------------------------------------------------------
    List<StudentSummaryProjection> findProjectedByActive(boolean active);
}
