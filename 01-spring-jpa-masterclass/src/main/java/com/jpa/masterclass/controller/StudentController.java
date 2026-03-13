package com.jpa.masterclass.controller;

import com.jpa.masterclass.dto.StudentDto;
import com.jpa.masterclass.dto.StudentSummaryProjection;
import com.jpa.masterclass.entity.Student;
import com.jpa.masterclass.entity.StudentType;
import com.jpa.masterclass.service.StudentService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * ============================================================
 * LESSON: REST Controller — full CRUD + extras
 * ============================================================
 *
 * Endpoints:
 *   POST   /api/students               → create
 *   GET    /api/students               → list all (pageable)
 *   GET    /api/students/{id}          → get by id
 *   GET    /api/students/email/{email} → get by email
 *   PUT    /api/students/{id}          → update
 *   DELETE /api/students/{id}          → delete
 *   PATCH  /api/students/{id}/deactivate
 *   POST   /api/students/{id}/courses/{courseId}   → enroll
 *   DELETE /api/students/{id}/courses/{courseId}   → drop
 *   GET    /api/students/summaries     → projection demo
 *   GET    /api/students/count         → count active
 *   DELETE /api/students/inactive      → bulk delete
 */
@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @PostMapping
    public ResponseEntity<StudentDto> create(@Valid @RequestBody Student student) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(studentService.createStudent(student));
    }

    @GetMapping
    public Page<StudentDto> getAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "lastName") String sortBy) {
        return studentService.findAllPaged(page, size, sortBy);
    }

    @GetMapping("/active")
    public Page<StudentDto> getActive(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return studentService.findActiveStudentsPaged(page, size);
    }

    @GetMapping("/type/{type}")
    public Page<StudentDto> getByType(
            @PathVariable StudentType type,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return studentService.findByType(type, page, size);
    }

    @GetMapping("/{id}")
    public StudentDto getById(@PathVariable Long id) {
        return studentService.findById(id);
    }

    @GetMapping("/email/{email}")
    public StudentDto getByEmail(@PathVariable String email) {
        return studentService.findByEmail(email);
    }

    @GetMapping("/summaries")
    public List<StudentSummaryProjection> getSummaries() {
        return studentService.findActiveSummaries();
    }

    @GetMapping("/count")
    public long countActive() {
        return studentService.countActiveStudents();
    }

    @PutMapping("/{id}")
    public StudentDto update(@PathVariable Long id,
                             @Valid @RequestBody Student student) {
        return studentService.updateStudent(id, student);
    }

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<Void> deactivate(@PathVariable Long id) {
        studentService.deactivateStudent(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        studentService.deleteStudent(id);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/inactive")
    public ResponseEntity<Integer> purgeInactive() {
        return ResponseEntity.ok(studentService.purgeInactiveStudents());
    }

    @PostMapping("/{studentId}/courses/{courseId}")
    public StudentDto enrollInCourse(@PathVariable Long studentId,
                                     @PathVariable Long courseId) {
        return studentService.enrollInCourse(studentId, courseId);
    }

    @DeleteMapping("/{studentId}/courses/{courseId}")
    public StudentDto dropCourse(@PathVariable Long studentId,
                                 @PathVariable Long courseId) {
        return studentService.dropCourse(studentId, courseId);
    }
}
