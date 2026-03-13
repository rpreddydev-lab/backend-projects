package com.audit.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

import java.util.List;

public class EmployeeRequest {

    @NotBlank
    private String firstName;

    @NotBlank
    private String lastName;

    @Email @NotBlank
    private String email;

    @NotBlank
    private String department;

    @NotBlank
    private String position;

    @Positive
    private Double salary;

    private List<String> skills;

    public String getFirstName()          { return firstName;  }
    public void   setFirstName(String n)  { this.firstName = n; }
    public String getLastName()           { return lastName;   }
    public void   setLastName(String n)   { this.lastName  = n; }
    public String getEmail()              { return email;      }
    public void   setEmail(String e)      { this.email     = e; }
    public String getDepartment()         { return department; }
    public void   setDepartment(String d) { this.department = d; }
    public String getPosition()           { return position;   }
    public void   setPosition(String p)   { this.position  = p; }
    public Double getSalary()             { return salary;     }
    public void   setSalary(Double s)     { this.salary    = s; }
    public List<String> getSkills()       { return skills;     }
    public void   setSkills(List<String> s) { this.skills  = s; }
}
