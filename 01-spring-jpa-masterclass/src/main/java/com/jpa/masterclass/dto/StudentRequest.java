package com.jpa.masterclass.dto;

import com.jpa.masterclass.entity.StudentType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Request DTO for creating/updating a Student. */
public class StudentRequest {

    @NotBlank(message = "First name is required")
    private String firstName;

    @NotBlank(message = "Last name is required")
    private String lastName;

    @Email(message = "Valid email required")
    @NotBlank(message = "Email is required")
    private String email;

    @NotNull(message = "Student type is required")
    private StudentType studentType;

    private String street;
    private String city;
    private String state;
    private String zipCode;
    private String country;

    public String getFirstName(){return firstName;} public void setFirstName(String v){firstName=v;}
    public String getLastName(){return lastName;} public void setLastName(String v){lastName=v;}
    public String getEmail(){return email;} public void setEmail(String v){email=v;}
    public StudentType getStudentType(){return studentType;} public void setStudentType(StudentType v){studentType=v;}
    public String getStreet(){return street;} public void setStreet(String v){street=v;}
    public String getCity(){return city;} public void setCity(String v){city=v;}
    public String getState(){return state;} public void setState(String v){state=v;}
    public String getZipCode(){return zipCode;} public void setZipCode(String v){zipCode=v;}
    public String getCountry(){return country;} public void setCountry(String v){country=v;}
}

