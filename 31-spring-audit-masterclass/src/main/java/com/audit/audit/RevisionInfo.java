package com.audit.audit;

import com.audit.domain.CustomRevisionEntity;
import org.hibernate.envers.RevisionType;

/**
 * RevisionInfo — DTO wrapping an Envers revision query row.
 *
 * @param <T> the audited entity type
 */
public class RevisionInfo<T> {

    private final T entity;
    private final CustomRevisionEntity revision;
    private final RevisionType revisionType;

    public RevisionInfo(T entity, CustomRevisionEntity revision, RevisionType revisionType) {
        this.entity       = entity;
        this.revision     = revision;
        this.revisionType = revisionType;
    }

    public T                    getEntity()       { return entity;       }
    public CustomRevisionEntity getRevision()     { return revision;     }
    public RevisionType         getRevisionType() { return revisionType; }

    /** Human-readable revision type: ADD, MOD, DEL */
    public String getRevisionTypeName() { return revisionType.name(); }

    public int    getRevisionNumber()   { return revision.getId();        }
    public String getUsername()         { return revision.getUsername();  }
    public String getClientIp()         { return revision.getClientIp(); }
}
