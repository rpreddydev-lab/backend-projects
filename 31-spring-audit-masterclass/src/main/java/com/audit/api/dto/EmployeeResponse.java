package com.audit.api.dto;

import com.audit.domain.Employee;

import java.time.Instant;
import java.util.List;

public class EmployeeResponse {

    private Long   id;
    private String firstName;
    private String lastName;
    private String email;
    private String department;
    private String position;
    private Double salary;
    private List<String> skills;
    private Instant createdAt;
    private Instant updatedAt;
    private String  createdBy;
    private String  lastModifiedBy;

    public static EmployeeResponse from(Employee e) {
        EmployeeResponse r = new EmployeeResponse();
        r.id             = e.getId();
        r.firstName      = e.getFirstName();
        r.lastName       = e.getLastName();
        r.email          = e.getEmail();
        r.department     = e.getDepartment();
        r.position       = e.getPosition();
        r.salary         = e.getSalary();
        r.skills         = e.getSkills();
        r.createdAt      = e.getCreatedAt();
        r.updatedAt      = e.getUpdatedAt();
        r.createdBy      = e.getCreatedBy();
        r.lastModifiedBy = e.getLastModifiedBy();
        return r;
    }

    public Long   getId()             { return id;            }
    public String getFirstName()      { return firstName;     }
    public String getLastName()       { return lastName;      }
    public String getEmail()          { return email;         }
    public String getDepartment()     { return department;    }
    public String getPosition()       { return position;      }
    public Double getSalary()         { return salary;        }
    public List<String> getSkills()   { return skills;        }
    public Instant getCreatedAt()     { return createdAt;     }
    public Instant getUpdatedAt()     { return updatedAt;     }
    public String  getCreatedBy()     { return createdBy;     }
    public String  getLastModifiedBy(){ return lastModifiedBy;}
}
