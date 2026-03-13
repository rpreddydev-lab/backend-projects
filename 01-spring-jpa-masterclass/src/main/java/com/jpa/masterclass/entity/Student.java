package com.jpa.masterclass.entity;

import com.jpa.masterclass.audit.AuditableEntity;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.*;

@Entity
@Table(
    name = "students",
    indexes = {
        @Index(name = "idx_student_email", columnList = "email"),
        @Index(name = "idx_student_last_name", columnList = "last_name")
    },
    uniqueConstraints = {
        @UniqueConstraint(name = "uc_student_email", columnNames = "email")
    }
)
@NamedQuery(name = "Student.findByLastName",
    query = "SELECT s FROM Student s WHERE s.lastName = :lastName")
@NamedQuery(name = "Student.findActiveStudents",
    query = "SELECT s FROM Student s WHERE s.active = true ORDER BY s.lastName")
public class Student extends AuditableEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    private Integer version;

    @NotBlank @Size(min = 2, max = 50)
    @Column(name = "first_name", nullable = false, length = 50)
    private String firstName;

    @NotBlank
    @Column(name = "last_name", nullable = false, length = 50)
    private String lastName;

    @Column(nullable = false, unique = true)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StudentType studentType = StudentType.UNDERGRADUATE;

    @Column(nullable = false)
    private boolean active = true;

    @Embedded
    @AttributeOverrides({ @AttributeOverride(name = "zipCode", column = @Column(name = "zip_code")) })
    private Address address;

    @Transient
    private String fullName;

    @OneToOne(mappedBy = "student", cascade = CascadeType.ALL, fetch = FetchType.LAZY, orphanRemoval = true)
    StudentProfile profile;

    @ManyToMany(fetch = FetchType.LAZY, cascade = {CascadeType.PERSIST, CascadeType.MERGE})
    @JoinTable(name = "student_courses",
        joinColumns = @JoinColumn(name = "student_id"),
        inverseJoinColumns = @JoinColumn(name = "course_id"))
    Set<Course> courses = new HashSet<>();

    public Student() {}

    public static Builder builder() { return new Builder(); }

    public static final class Builder {
        private Long id; private Integer version;
        private String firstName, lastName, email;
        private StudentType studentType = StudentType.UNDERGRADUATE;
        private boolean active = true;
        private Address address; private StudentProfile profile;
        private Set<Course> courses = new HashSet<>();
        public Builder id(Long v){id=v;return this;}
        public Builder version(Integer v){version=v;return this;}
        public Builder firstName(String v){firstName=v;return this;}
        public Builder lastName(String v){lastName=v;return this;}
        public Builder email(String v){email=v;return this;}
        public Builder studentType(StudentType v){studentType=v;return this;}
        public Builder active(boolean v){active=v;return this;}
        public Builder address(Address v){address=v;return this;}
        public Builder profile(StudentProfile v){profile=v;return this;}
        public Builder courses(Set<Course> v){courses=v;return this;}
        public Student build(){
            Student s=new Student();
            s.id=id;s.version=version;s.firstName=firstName;
            s.lastName=lastName;s.email=email;s.studentType=studentType;
            s.active=active;s.address=address;s.profile=profile;s.courses=courses;
            return s;
        }
    }

    public Long getId(){return id;}
    public void setId(Long v){id=v;}
    public Integer getVersion(){return version;}
    public void setVersion(Integer v){version=v;}
    public String getFirstName(){return firstName;}
    public void setFirstName(String v){firstName=v;}
    public String getLastName(){return lastName;}
    public void setLastName(String v){lastName=v;}
    public String getEmail(){return email;}
    public void setEmail(String v){email=v;}
    public StudentType getStudentType(){return studentType;}
    public void setStudentType(StudentType v){studentType=v;}
    public boolean isActive(){return active;}
    public void setActive(boolean v){active=v;}
    public Address getAddress(){return address;}
    public void setAddress(Address v){address=v;}
    public StudentProfile getProfile(){return profile;}
    public Set<Course> getCourses(){return courses;}
    public void setCourses(Set<Course> v){courses=v;}
    public String getFullName(){return firstName+" "+lastName;}

    public void setProfile(StudentProfile p){
        if(p==null){if(this.profile!=null)this.profile.setStudent(null);}
        else{p.setStudent(this);}
        this.profile=p;
    }
    public void addCourse(Course c){courses.add(c);c.getStudents().add(this);}
    public void removeCourse(Course c){courses.remove(c);c.getStudents().remove(this);}

    @Override public boolean equals(Object o){
        if(this==o)return true;
        if(!(o instanceof Student x))return false;
        return email!=null&&email.equals(x.email);
    }
    @Override public int hashCode(){return Objects.hashCode(email);}
    @Override public String toString(){return "Student{id="+id+", email='"+email+"'}";}
}
