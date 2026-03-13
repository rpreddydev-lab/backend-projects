package com.jpa.masterclass.repository;

import com.jpa.masterclass.entity.Course;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * ============================================================
 * LESSON: Course Repository
 * ============================================================
 *
 * Demonstrates querying the ManyToMany side and using
 * @Query with JOIN through the join table.
 */
public interface CourseRepository extends JpaRepository<Course, Long> {

    Optional<Course> findByCode(String code);

    boolean existsByCode(String code);

    Page<Course> findAll(Pageable pageable);

    List<Course> findByTitleContainingIgnoreCase(String title);

    // Find courses for a specific student (traverse ManyToMany)
    @Query("SELECT c FROM Course c JOIN c.students s WHERE s.id = :studentId")
    List<Course> findCoursesByStudentId(@Param("studentId") Long studentId);

    // Courses with more than N students enrolled
    @Query("SELECT c FROM Course c WHERE SIZE(c.students) >= :minStudents")
    List<Course> findPopularCourses(@Param("minStudents") int minStudents);

    // Courses with their enrollment count
    @Query("SELECT c.title, COUNT(s) FROM Course c LEFT JOIN c.students s GROUP BY c.title ORDER BY COUNT(s) DESC")
    List<Object[]> findCourseEnrollmentStats();
}
