package com.audit.api.dto;

import com.audit.domain.Department;

import java.time.Instant;

public class DepartmentResponse {

    private Long    id;
    private String  name;
    private String  description;
    private String  location;
    private boolean active;
    private Instant createdAt;
    private Instant updatedAt;
    private String  createdBy;
    private String  lastModifiedBy;

    public static DepartmentResponse from(Department d) {
        DepartmentResponse r = new DepartmentResponse();
        r.id             = d.getId();
        r.name           = d.getName();
        r.description    = d.getDescription();
        r.location       = d.getLocation();
        r.active         = d.isActive();
        r.createdAt      = d.getCreatedAt();
        r.updatedAt      = d.getUpdatedAt();
        r.createdBy      = d.getCreatedBy();
        r.lastModifiedBy = d.getLastModifiedBy();
        return r;
    }

    public Long    getId()             { return id;             }
    public String  getName()           { return name;           }
    public String  getDescription()    { return description;    }
    public String  getLocation()       { return location;       }
    public boolean isActive()          { return active;         }
    public Instant getCreatedAt()      { return createdAt;      }
    public Instant getUpdatedAt()      { return updatedAt;      }
    public String  getCreatedBy()      { return createdBy;      }
    public String  getLastModifiedBy() { return lastModifiedBy; }
}
