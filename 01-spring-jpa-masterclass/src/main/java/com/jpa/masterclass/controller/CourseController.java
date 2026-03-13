package com.jpa.masterclass.controller;

import com.jpa.masterclass.entity.Course;
import com.jpa.masterclass.exception.DuplicateResourceException;
import com.jpa.masterclass.exception.ResourceNotFoundException;
import com.jpa.masterclass.repository.CourseRepository;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Courses — ManyToMany demo
 */
@RestController
@RequestMapping("/api/courses")
public class CourseController {

    private final CourseRepository courseRepository;

    public CourseController(CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    @PostMapping
    @Transactional
    public ResponseEntity<Course> create(@Valid @RequestBody Course course) {
        if (courseRepository.existsByCode(course.getCode())) {
            throw new DuplicateResourceException("Course", "code", course.getCode());
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(courseRepository.save(course));
    }

    @GetMapping
    public Page<Course> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return courseRepository.findAll(PageRequest.of(page, size));
    }

    @GetMapping("/{id}")
    public Course getById(@PathVariable Long id) {
        return courseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Course", id));
    }

    @GetMapping("/code/{code}")
    public Course getByCode(@PathVariable String code) {
        return courseRepository.findByCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Course", "code", code));
    }

    @GetMapping("/search")
    public List<Course> search(@RequestParam String title) {
        return courseRepository.findByTitleContainingIgnoreCase(title);
    }

    @GetMapping("/popular")
    public List<Course> getPopular(@RequestParam(defaultValue = "1") int minStudents) {
        return courseRepository.findPopularCourses(minStudents);
    }

    @GetMapping("/enrollment-stats")
    public List<Object[]> enrollmentStats() {
        return courseRepository.findCourseEnrollmentStats();
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        if (!courseRepository.existsById(id)) {
            throw new ResourceNotFoundException("Course", id);
        }
        courseRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
