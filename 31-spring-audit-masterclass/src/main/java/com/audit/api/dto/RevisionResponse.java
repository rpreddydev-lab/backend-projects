package com.audit.api.dto;

import com.audit.audit.RevisionInfo;
import com.audit.domain.Employee;
import org.hibernate.envers.RevisionType;

import java.time.Instant;

/** DTO for a single revision entry in the audit history endpoint. */
public class RevisionResponse {

    private int    revisionNumber;
    private String revisionType;
    private String username;
    private String clientIp;
    private Instant timestamp;
    private Object entitySnapshot;

    public static RevisionResponse from(RevisionInfo<Employee> info) {
        RevisionResponse r = new RevisionResponse();
        r.revisionNumber  = info.getRevisionNumber();
        r.revisionType    = info.getRevisionTypeName();
        r.username        = info.getUsername();
        r.clientIp        = info.getClientIp();
        r.timestamp       = info.getRevision().getTimestampAsInstant();
        r.entitySnapshot  = info.getRevisionType() == RevisionType.DEL
                ? null
                : EmployeeResponse.from(info.getEntity());
        return r;
    }

    public int    getRevisionNumber()  { return revisionNumber; }
    public String getRevisionType()    { return revisionType;   }
    public String getUsername()        { return username;       }
    public String getClientIp()        { return clientIp;       }
    public Instant getTimestamp()      { return timestamp;      }
    public Object getEntitySnapshot()  { return entitySnapshot; }
}
