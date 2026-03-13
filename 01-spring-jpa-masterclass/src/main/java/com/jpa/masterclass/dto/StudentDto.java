package com.jpa.masterclass.dto;

import com.jpa.masterclass.entity.StudentType;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * LESSON: DTOs decouple your API contract from your entity model.
 * Benefits: never expose @Version or auditing fields, control JSON output,
 * avoid serializing lazy-loaded collections, combine multiple entities.
 */
public class StudentDto {

    private Long id;
    private String firstName;
    private String lastName;
    private String email;
    private StudentType studentType;
    private boolean active;
    private String city;
    private String country;
    private Set<String> courseNames;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String createdBy;

    public StudentDto() {}

    public static Builder builder() { return new Builder(); }
    public static final class Builder {
        private Long id; private String firstName, lastName, email, city, country, createdBy;
        private StudentType studentType; private boolean active;
        private Set<String> courseNames;
        private LocalDateTime createdAt, updatedAt;
        public Builder id(Long v){id=v;return this;}
        public Builder firstName(String v){firstName=v;return this;}
        public Builder lastName(String v){lastName=v;return this;}
        public Builder email(String v){email=v;return this;}
        public Builder studentType(StudentType v){studentType=v;return this;}
        public Builder active(boolean v){active=v;return this;}
        public Builder city(String v){city=v;return this;}
        public Builder country(String v){country=v;return this;}
        public Builder courseNames(Set<String> v){courseNames=v;return this;}
        public Builder createdAt(LocalDateTime v){createdAt=v;return this;}
        public Builder updatedAt(LocalDateTime v){updatedAt=v;return this;}
        public Builder createdBy(String v){createdBy=v;return this;}
        public StudentDto build(){
            StudentDto d=new StudentDto();
            d.id=id;d.firstName=firstName;d.lastName=lastName;d.email=email;
            d.studentType=studentType;d.active=active;d.city=city;d.country=country;
            d.courseNames=courseNames;d.createdAt=createdAt;d.updatedAt=updatedAt;d.createdBy=createdBy;
            return d;
        }
    }

    public Long getId(){return id;} public void setId(Long v){id=v;}
    public String getFirstName(){return firstName;} public void setFirstName(String v){firstName=v;}
    public String getLastName(){return lastName;} public void setLastName(String v){lastName=v;}
    public String getEmail(){return email;} public void setEmail(String v){email=v;}
    public StudentType getStudentType(){return studentType;} public void setStudentType(StudentType v){studentType=v;}
    public boolean isActive(){return active;} public void setActive(boolean v){active=v;}
    public String getCity(){return city;} public void setCity(String v){city=v;}
    public String getCountry(){return country;} public void setCountry(String v){country=v;}
    public Set<String> getCourseNames(){return courseNames;} public void setCourseNames(Set<String> v){courseNames=v;}
    public LocalDateTime getCreatedAt(){return createdAt;} public void setCreatedAt(LocalDateTime v){createdAt=v;}
    public LocalDateTime getUpdatedAt(){return updatedAt;} public void setUpdatedAt(LocalDateTime v){updatedAt=v;}
    public String getCreatedBy(){return createdBy;} public void setCreatedBy(String v){createdBy=v;}
}

