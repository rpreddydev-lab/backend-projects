package com.audit.api.dto;

import jakarta.validation.constraints.NotBlank;

public class DepartmentRequest {

    @NotBlank(message = "Name is required")
    private String name;

    private String description;

    @NotBlank(message = "Location is required")
    private String location;

    private boolean active = true;

    public String  getName()        { return name;        }
    public void    setName(String v){ name = v;            }
    public String  getDescription() { return description;  }
    public void    setDescription(String v){ description = v; }
    public String  getLocation()    { return location;     }
    public void    setLocation(String v){ location = v;   }
    public boolean isActive()       { return active;       }
    public void    setActive(boolean v){ active = v;       }
}
