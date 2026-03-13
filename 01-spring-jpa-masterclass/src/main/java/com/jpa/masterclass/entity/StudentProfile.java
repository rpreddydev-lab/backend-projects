package com.jpa.masterclass.entity;

import jakarta.persistence.*;
import java.util.Objects;

/**
 * LESSON: @OneToOne owning side.
 * This table has the FK column (student_id).
 * optional = false -> student_id is NOT NULL.
 * fetch = LAZY -> don't auto-load Student when loading Profile (avoids N+1).
 */
@Entity
@Table(name = "student_profiles")
public class StudentProfile {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private String bio;
    private String linkedInUrl;
    private String githubUrl;
    private Integer gpa;
    private String major;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "student_id", nullable = false)
    private Student student;

    public StudentProfile() {}

    public static Builder builder() { return new Builder(); }
    public static final class Builder {
        private Long id; private String bio, linkedInUrl, githubUrl, major;
        private Integer gpa; private Student student;
        public Builder id(Long v){id=v;return this;}
        public Builder bio(String v){bio=v;return this;}
        public Builder linkedInUrl(String v){linkedInUrl=v;return this;}
        public Builder githubUrl(String v){githubUrl=v;return this;}
        public Builder gpa(Integer v){gpa=v;return this;}
        public Builder major(String v){major=v;return this;}
        public Builder student(Student v){student=v;return this;}
        public StudentProfile build(){
            StudentProfile p=new StudentProfile();
            p.id=id;p.bio=bio;p.linkedInUrl=linkedInUrl;p.githubUrl=githubUrl;
            p.gpa=gpa;p.major=major;p.student=student;
            return p;
        }
    }

    public Long getId(){return id;} public void setId(Long v){id=v;}
    public String getBio(){return bio;} public void setBio(String v){bio=v;}
    public String getLinkedInUrl(){return linkedInUrl;} public void setLinkedInUrl(String v){linkedInUrl=v;}
    public String getGithubUrl(){return githubUrl;} public void setGithubUrl(String v){githubUrl=v;}
    public Integer getGpa(){return gpa;} public void setGpa(Integer v){gpa=v;}
    public String getMajor(){return major;} public void setMajor(String v){major=v;}
    public Student getStudent(){return student;} public void setStudent(Student v){student=v;}

    @Override public boolean equals(Object o){
        if(this==o)return true;
        if(!(o instanceof StudentProfile x))return false;
        return id!=null&&id.equals(x.id);
    }
    @Override public int hashCode(){return Objects.hashCode(id);}
    @Override public String toString(){return "StudentProfile{id="+id+", major='"+major+"'}";}
}
