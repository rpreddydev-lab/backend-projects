package com.jpa.masterclass.entity;

import com.jpa.masterclass.audit.AuditableEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * LESSON: @ManyToOne — owning side (holds the FK column department_id).
 * fetch = LAZY is critical — EAGER (the default) causes N+1 problems.
 * @JoinColumn(name="department_id") specifies the FK column name.
 * BigDecimal for money — never use double/float for currency.
 */
@Entity
@Table(name = "employees")
public class Employee extends AuditableEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Version private Integer version;
    @NotBlank @Column(name = "first_name", nullable = false) private String firstName;
    @NotBlank @Column(name = "last_name", nullable = false) private String lastName;
    @Email @NotBlank @Column(nullable = false, unique = true) private String email;
    @NotNull @Column(nullable = false, precision = 10, scale = 2) private BigDecimal salary;
    @Column(name = "hire_date") private LocalDate hireDate;
    @Column(name = "job_title", length = 100) private String jobTitle;

    /** MANY side — fetch LAZY to avoid N+1. FK column department_id lives here. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    public Employee() {}

    public static Builder builder() { return new Builder(); }
    public static final class Builder {
        private Long id; private Integer version;
        private String firstName, lastName, email, jobTitle;
        private BigDecimal salary; private LocalDate hireDate;
        private Department department;
        public Builder id(Long v){id=v;return this;}
        public Builder version(Integer v){version=v;return this;}
        public Builder firstName(String v){firstName=v;return this;}
        public Builder lastName(String v){lastName=v;return this;}
        public Builder email(String v){email=v;return this;}
        public Builder salary(BigDecimal v){salary=v;return this;}
        public Builder hireDate(LocalDate v){hireDate=v;return this;}
        public Builder jobTitle(String v){jobTitle=v;return this;}
        public Builder department(Department v){department=v;return this;}
        public Employee build(){
            Employee e=new Employee();
            e.id=id;e.version=version;e.firstName=firstName;e.lastName=lastName;
            e.email=email;e.salary=salary;e.hireDate=hireDate;
            e.jobTitle=jobTitle;e.department=department;
            return e;
        }
    }

    public Long getId(){return id;} public void setId(Long v){id=v;}
    public Integer getVersion(){return version;} public void setVersion(Integer v){version=v;}
    public String getFirstName(){return firstName;} public void setFirstName(String v){firstName=v;}
    public String getLastName(){return lastName;} public void setLastName(String v){lastName=v;}
    public String getEmail(){return email;} public void setEmail(String v){email=v;}
    public BigDecimal getSalary(){return salary;} public void setSalary(BigDecimal v){salary=v;}
    public LocalDate getHireDate(){return hireDate;} public void setHireDate(LocalDate v){hireDate=v;}
    public String getJobTitle(){return jobTitle;} public void setJobTitle(String v){jobTitle=v;}
    public Department getDepartment(){return department;} public void setDepartment(Department v){department=v;}

    @Override public boolean equals(Object o){
        if(this==o)return true;
        if(!(o instanceof Employee x))return false;
        return email!=null&&email.equals(x.email);
    }
    @Override public int hashCode(){return Objects.hashCode(email);}
    @Override public String toString(){return "Employee{id="+id+", email='"+email+"'}";}
}
