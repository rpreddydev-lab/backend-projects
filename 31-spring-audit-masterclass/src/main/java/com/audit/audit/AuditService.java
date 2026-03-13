package com.audit.audit;

import com.audit.domain.CustomRevisionEntity;
import jakarta.persistence.EntityManager;
import org.hibernate.envers.AuditReader;
import org.hibernate.envers.AuditReaderFactory;
import org.hibernate.envers.DefaultRevisionEntity;
import org.hibernate.envers.RevisionType;
import org.hibernate.envers.query.AuditEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * AuditService — wraps Hibernate Envers AuditReader for querying revision history.
 *
 * Key operations:
 *   - getRevisions(entityClass, id)  → all revisions for a given entity id
 *   - getRevisionAt(entityClass, id, revNum) → state of entity at specific revision
 *   - getRevisionMetadata(revNum)    → who/when/where for a revision number
 *   - getRevisionsAtTimestamp(...)   → time-travel query
 *   - countRevisions(entityClass, id)
 */
@Service
@Transactional(readOnly = true)
public class AuditService {

    private final EntityManager entityManager;

    public AuditService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    private AuditReader auditReader() {
        return AuditReaderFactory.get(entityManager);
    }

    /**
     * Returns the complete revision history for an entity.
     * Each element is an Object[] = {entity, revisionEntity, revisionType}.
     */
    @SuppressWarnings("unchecked")
    public <T> List<RevisionInfo<T>> getRevisions(Class<T> entityClass, Object id) {
        AuditReader reader = auditReader();

        List<Object[]> rows = reader.createQuery()
                .forRevisionsOfEntity(entityClass, false, true)
                .add(AuditEntity.id().eq(id))
                .addOrder(AuditEntity.revisionNumber().asc())
                .getResultList();

        return rows.stream().map(row -> {
            T entity           = entityClass.cast(row[0]);
            CustomRevisionEntity rev = (CustomRevisionEntity) row[1];
            RevisionType type  = (RevisionType) row[2];
            return new RevisionInfo<>(entity, rev, type);
        }).collect(Collectors.toList());
    }

    /**
     * Returns the state of the entity at a specific revision number.
     */
    public <T> T getEntityAtRevision(Class<T> entityClass, Object id, Number revisionNumber) {
        return auditReader().find(entityClass, id, revisionNumber);
    }

    /**
     * Returns all revision numbers for a given entity instance.
     */
    @SuppressWarnings("unchecked")
    public <T> List<Number> getRevisionNumbers(Class<T> entityClass, Object id) {
        return auditReader().getRevisions(entityClass, id);
    }

    /**
     * Returns the CustomRevisionEntity (metadata) for a given revision number.
     */
    public CustomRevisionEntity getRevisionMetadata(Number revisionNumber) {
        return auditReader().findRevision(CustomRevisionEntity.class, revisionNumber);
    }

    /**
     * Returns the state of an entity as it was at a given timestamp (epoch millis).
     */
    public <T> T getEntityAtDate(Class<T> entityClass, Object id, long epochMillis) {
        Number rev = auditReader().getRevisionNumberForDate(
                new java.util.Date(epochMillis));
        return auditReader().find(entityClass, id, rev);
    }

    /**
     * Returns the count of revisions for a given entity instance.
     */
    public <T> long countRevisions(Class<T> entityClass, Object id) {
        return getRevisionNumbers(entityClass, id).size();
    }

    /**
     * Returns all entity IDs modified in a given revision.
     */
    @SuppressWarnings("unchecked")
    public <T> List<Object> getEntitiesModifiedAtRevision(Class<T> entityClass, Number revisionNumber) {
        return auditReader().createQuery()
                .forEntitiesModifiedAtRevision(entityClass, revisionNumber)
                .getResultList();
    }
}
