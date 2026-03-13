package com.audit.service;

import com.audit.domain.Department;
import com.audit.repository.DepartmentRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class DepartmentService {

    private final DepartmentRepository departmentRepository;

    public DepartmentService(DepartmentRepository departmentRepository) {
        this.departmentRepository = departmentRepository;
    }

    @Transactional(readOnly = true)
    public List<Department> findAll() {
        return departmentRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Department findById(Long id) {
        return departmentRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Department not found: " + id));
    }

    public Department create(Department department) {
        if (departmentRepository.findByName(department.getName()).isPresent()) {
            throw new IllegalArgumentException("Department name already exists: " + department.getName());
        }
        return departmentRepository.save(department);
    }

    public Department update(Long id, Department patch) {
        Department existing = findById(id);
        if (patch.getName()        != null) existing.setName(patch.getName());
        if (patch.getDescription() != null) existing.setDescription(patch.getDescription());
        if (patch.getLocation()    != null) existing.setLocation(patch.getLocation());
        existing.setActive(patch.isActive());
        return departmentRepository.save(existing);
    }

    public void delete(Long id) {
        departmentRepository.delete(findById(id));
    }
}
