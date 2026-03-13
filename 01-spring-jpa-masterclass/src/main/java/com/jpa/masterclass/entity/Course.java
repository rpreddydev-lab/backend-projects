package com.jpa.masterclass.entity;

import com.jpa.masterclass.audit.AuditableEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import java.util.*;

/**
 * LESSON: @ManyToMany inverse side.
 * mappedBy = "courses" points to the field name in Student (owning side).
 * No @JoinTable here — it is defined on the owning side (Student).
 * Use Set (not List) for ManyToMany to avoid Hibernate's delete-all+re-insert.
 */
@Entity
@Table(name = "courses")
public class Course extends AuditableEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @NotBlank @Column(nullable = false, unique = true) private String code;
    @NotBlank @Column(nullable = false) private String title;
    @Column(length = 1000) private String description;
    @Positive private Integer credits;

    @ManyToMany(mappedBy = "courses", fetch = FetchType.LAZY)
    private Set<Student> students = new HashSet<>();

    public Course() {}

    public static Builder builder() { return new Builder(); }
    public static final class Builder {
        private Long id; private String code, title, description;
        private Integer credits;
        public Builder id(Long v){id=v;return this;}
        public Builder code(String v){code=v;return this;}
        public Builder title(String v){title=v;return this;}
        public Builder description(String v){description=v;return this;}
        public Builder credits(Integer v){credits=v;return this;}
        public Course build(){
            Course c=new Course();
            c.id=id;c.code=code;c.title=title;c.description=description;c.credits=credits;
            return c;
        }
    }

    public Long getId(){return id;} public void setId(Long v){id=v;}
    public String getCode(){return code;} public void setCode(String v){code=v;}
    public String getTitle(){return title;} public void setTitle(String v){title=v;}
    public String getDescription(){return description;} public void setDescription(String v){description=v;}
    public Integer getCredits(){return credits;} public void setCredits(Integer v){credits=v;}
    public Set<Student> getStudents(){return students;} public void setStudents(Set<Student> v){students=v;}

    @Override public boolean equals(Object o){
        if(this==o)return true;
        if(!(o instanceof Course x))return false;
        return code!=null&&code.equals(x.code);
    }
    @Override public int hashCode(){return Objects.hashCode(code);}
    @Override public String toString(){return "Course{id="+id+", code='"+code+"', title='"+title+"'}";}
}
