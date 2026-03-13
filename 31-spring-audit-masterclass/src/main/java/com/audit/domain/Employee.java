package com.audit.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.Where;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Employee — a fully audited entity demonstrating:
 *
 *  1. Spring Data JPA auditing (@CreatedDate, @LastModifiedDate,
 *     @CreatedBy, @LastModifiedBy)
 *  2. Hibernate Envers (@Audited) — every CUD operation produces a revision
 *  3. Soft delete (@SQLDelete + @Where) — "deletes" set deleted=true
 *  4. @NotAudited on the password field
 */
@Entity
@Table(name = "employees")
@EntityListeners(AuditingEntityListener.class)
@Audited
@SQLDelete(sql = "UPDATE employees SET deleted = true WHERE id = ?")
@Where(clause = "deleted = false")
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String firstName;

    @NotBlank
    @Column(nullable = false)
    private String lastName;

    @Email
    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String department;

    @Column(nullable = false)
    private String position;

    @Column(nullable = false)
    private Double salary;

    /** Password — audited in revision table but @NotAudited so changes not tracked */
    @NotAudited
    private String password;

    /** Soft delete flag — audited so we can see when the record was logically deleted */
    @Column(nullable = false)
    private boolean deleted = false;

    // ─── Spring Data JPA Audit fields ─────────────────────────────────────────

    @CreatedDate
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(nullable = false)
    private Instant updatedAt;

    @CreatedBy
    @Column(nullable = false, updatable = false)
    private String createdBy;

    @LastModifiedBy
    @Column(nullable = false)
    private String lastModifiedBy;

    // ─── Many-to-many with Department tags (demonstrates @AuditJoinTable) ─────

    @ElementCollection
    @CollectionTable(name = "employee_skills", joinColumns = @JoinColumn(name = "employee_id"))
    @Column(name = "skill")
    @Audited   // element collection also tracked
    private List<String> skills = new ArrayList<>();

    // ─── Constructors ─────────────────────────────────────────────────────────

    public Employee() {}

    public Employee(String firstName, String lastName, String email,
                    String department, String position, Double salary) {
        this.firstName  = firstName;
        this.lastName   = lastName;
        this.email      = email;
        this.department = department;
        this.position   = position;
        this.salary     = salary;
    }

    // ─── Accessors ────────────────────────────────────────────────────────────

    public Long   getId()             { return id;            }
    public String getFirstName()      { return firstName;     }
    public void   setFirstName(String n)    { this.firstName = n;  }
    public String getLastName()       { return lastName;      }
    public void   setLastName(String n)     { this.lastName  = n;  }
    public String getEmail()          { return email;         }
    public void   setEmail(String e)        { this.email     = e;  }
    public String getDepartment()     { return department;    }
    public void   setDepartment(String d)   { this.department = d; }
    public String getPosition()       { return position;      }
    public void   setPosition(String p)     { this.position  = p;  }
    public Double getSalary()         { return salary;        }
    public void   setSalary(Double s)       { this.salary    = s;  }
    public String getPassword()       { return password;      }
    public void   setPassword(String p)     { this.password  = p;  }
    public boolean isDeleted()        { return deleted;       }
    public void   setDeleted(boolean d)     { this.deleted   = d;  }
    public Instant getCreatedAt()     { return createdAt;     }
    public Instant getUpdatedAt()     { return updatedAt;     }
    public String getCreatedBy()      { return createdBy;     }
    public String getLastModifiedBy() { return lastModifiedBy;}
    public List<String> getSkills()   { return skills;        }
    public void setSkills(List<String> s) { this.skills = s; }
}
