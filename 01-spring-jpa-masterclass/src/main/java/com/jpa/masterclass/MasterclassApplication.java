package com.jpa.masterclass;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * ============================================================
 *   SPRING BOOT DATA JPA MASTERCLASS
 * ============================================================
 *
 * Topics covered in this application:
 *
 * 1. ENTITIES & BASIC MAPPINGS
 *    - @Entity, @Table, @Id, @GeneratedValue
 *    - @Column, @Enumerated, @Lob, @Temporal
 *    - @Transient (not persisted)
 *
 * 2. EMBEDDABLES
 *    - @Embeddable, @Embedded
 *    - @AttributeOverride
 *
 * 3. INHERITANCE STRATEGIES
 *    - SINGLE_TABLE   (@DiscriminatorColumn, @DiscriminatorValue)
 *    - TABLE_PER_CLASS
 *    - JOINED
 *
 * 4. RELATIONSHIPS
 *    - @OneToOne   (Student <-> StudentProfile)
 *    - @OneToMany  (Department -> Employees)
 *    - @ManyToOne  (Employee -> Department)
 *    - @ManyToMany (Student <-> Course)
 *    - Cascade types, FetchType (LAZY vs EAGER)
 *    - @JoinColumn, @JoinTable
 *    - Bidirectional vs Unidirectional
 *
 * 5. REPOSITORIES
 *    - CrudRepository
 *    - JpaRepository (extends PagingAndSortingRepository)
 *    - Custom query methods (derived query names)
 *    - @Query (JPQL & Native SQL)
 *    - @NamedQuery
 *    - @Modifying (UPDATE/DELETE)
 *    - @Param
 *
 * 6. PAGINATION & SORTING
 *    - Pageable, PageRequest, Sort
 *    - Page<T>, Slice<T>
 *
 * 7. TRANSACTIONS
 *    - @Transactional (propagation, isolation, readOnly, rollbackFor)
 *    - Programmatic transaction management
 *
 * 8. AUDITING
 *    - @EnableJpaAuditing
 *    - @CreatedDate, @LastModifiedDate
 *    - @CreatedBy, @LastModifiedBy
 *    - AuditorAware
 *
 * 9. PROJECTIONS & DTOs
 *    - Interface-based projections
 *    - Class-based projections (DTO constructors in JPQL)
 *    - @Value SpEL in projections
 *
 * 10. OPTIMISTIC LOCKING
 *    - @Version
 *
 * 11. VALIDATION
 *    - @NotNull, @NotBlank, @Size, @Email, @Min, @Max
 *
 * 12. EXCEPTION HANDLING
 *    - @ControllerAdvice / @ExceptionHandler
 *    - Custom exceptions
 */
@SpringBootApplication
@EnableJpaAuditing(auditorAwareRef = "auditorAware")
public class MasterclassApplication {

    public static void main(String[] args) {
        SpringApplication.run(MasterclassApplication.class, args);
    }
}
