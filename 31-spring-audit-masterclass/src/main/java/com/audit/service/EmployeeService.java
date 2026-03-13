package com.audit.service;

import com.audit.domain.Employee;
import com.audit.repository.EmployeeRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class EmployeeService {

    private final EmployeeRepository employeeRepository;

    public EmployeeService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    @Transactional(readOnly = true)
    public List<Employee> findAll() {
        return employeeRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Employee findById(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Employee not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<Employee> findByDepartment(String department) {
        return employeeRepository.findByDepartment(department);
    }

    public Employee create(Employee employee) {
        if (employeeRepository.findByEmail(employee.getEmail()).isPresent()) {
            throw new IllegalArgumentException("Email already exists: " + employee.getEmail());
        }
        return employeeRepository.save(employee);
    }

    public Employee update(Long id, Employee patch) {
        Employee existing = findById(id);
        if (patch.getFirstName()  != null) existing.setFirstName(patch.getFirstName());
        if (patch.getLastName()   != null) existing.setLastName(patch.getLastName());
        if (patch.getEmail()      != null) existing.setEmail(patch.getEmail());
        if (patch.getDepartment() != null) existing.setDepartment(patch.getDepartment());
        if (patch.getPosition()   != null) existing.setPosition(patch.getPosition());
        if (patch.getSalary()     != null) existing.setSalary(patch.getSalary());
        if (patch.getSkills()     != null) existing.setSkills(patch.getSkills());
        return employeeRepository.save(existing);
    }

    /** Soft delete — sets deleted=true via @SQLDelete */
    public void delete(Long id) {
        Employee e = findById(id);
        employeeRepository.delete(e);
    }
}
