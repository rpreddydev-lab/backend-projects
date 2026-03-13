package com.audit.domain;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import org.hibernate.envers.Audited;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

/**
 * Department — second audited entity.
 * Demonstrates cross-entity Envers revision queries.
 */
@Entity
@Table(name = "departments")
@EntityListeners(AuditingEntityListener.class)
@Audited
public class Department {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false, unique = true)
    private String name;

    @Column
    private String description;

    @Column(nullable = false)
    private String location;

    @Column(nullable = false)
    private boolean active = true;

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

    public Department() {}

    public Department(String name, String description, String location) {
        this.name        = name;
        this.description = description;
        this.location    = location;
    }

    public Long    getId()             { return id;            }
    public String  getName()           { return name;          }
    public void    setName(String n)   { this.name = n;        }
    public String  getDescription()    { return description;   }
    public void    setDescription(String d) { this.description = d; }
    public String  getLocation()       { return location;      }
    public void    setLocation(String l)    { this.location = l;    }
    public boolean isActive()          { return active;        }
    public void    setActive(boolean a)     { this.active = a;      }
    public Instant getCreatedAt()      { return createdAt;     }
    public Instant getUpdatedAt()      { return updatedAt;     }
    public String  getCreatedBy()      { return createdBy;     }
    public String  getLastModifiedBy() { return lastModifiedBy;}
}
