package com.jpa.masterclass.entity;

import com.jpa.masterclass.audit.AuditableEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.*;

/**
 * LESSON: @OneToMany / @ManyToOne — Department (ONE) <-> Employee (MANY).
 * The MANY side (Employee) owns the FK (department_id).
 * cascade = ALL + orphanRemoval: saving/deleting Dept saves/deletes Employees.
 * Helper methods addEmployee/removeEmployee keep BOTH sides in sync.
 * FetchType.LAZY (default for @OneToMany) — employees loaded only on access.
 */
@Entity
@Table(name = "departments")
public class Department extends AuditableEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Version private Integer version;
    @NotBlank @Column(nullable = false, unique = true, length = 100)
    private String name;
    @Column(length = 500) private String description;
    @NotNull @Positive @Column(nullable = false) private Double budget;

    @OneToMany(mappedBy = "department", cascade = CascadeType.ALL,
               orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Employee> employees = new ArrayList<>();

    public Department() {}

    public static Builder builder() { return new Builder(); }
    public static final class Builder {
        private Long id; private Integer version;
        private String name, description; private Double budget;
        private List<Employee> employees = new ArrayList<>();
        public Builder id(Long v){id=v;return this;}
        public Builder version(Integer v){version=v;return this;}
        public Builder name(String v){name=v;return this;}
        public Builder description(String v){description=v;return this;}
        public Builder budget(Double v){budget=v;return this;}
        public Department build(){
            Department d=new Department();
            d.id=id;d.version=version;d.name=name;d.description=description;
            d.budget=budget;d.employees=employees;
            return d;
        }
    }

    public Long getId(){return id;} public void setId(Long v){id=v;}
    public Integer getVersion(){return version;} public void setVersion(Integer v){version=v;}
    public String getName(){return name;} public void setName(String v){name=v;}
    public String getDescription(){return description;} public void setDescription(String v){description=v;}
    public Double getBudget(){return budget;} public void setBudget(Double v){budget=v;}
    public List<Employee> getEmployees(){return employees;} public void setEmployees(List<Employee> v){employees=v;}

    /** Always use helper methods to keep both sides in sync. */
    public void addEmployee(Employee e){employees.add(e);e.setDepartment(this);}
    public void removeEmployee(Employee e){employees.remove(e);e.setDepartment(null);}

    @Override public boolean equals(Object o){
        if(this==o)return true;
        if(!(o instanceof Department x))return false;
        return name!=null&&name.equals(x.name);
    }
    @Override public int hashCode(){return Objects.hashCode(name);}
    @Override public String toString(){return "Department{id="+id+", name='"+name+"'}";}
}
