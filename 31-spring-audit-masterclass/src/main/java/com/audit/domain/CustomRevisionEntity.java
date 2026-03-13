package com.audit.domain;

import jakarta.persistence.*;
import org.hibernate.envers.RevisionEntity;
import org.hibernate.envers.RevisionNumber;
import org.hibernate.envers.RevisionTimestamp;

import java.time.Instant;

/**
 * CustomRevisionEntity — extends Envers revision with extra audit metadata:
 *   - username   : who made the change (from SecurityContext)
 *   - clientIp   : remote IP of the HTTP request (set via listener)
 *   - changeReason: optional user-supplied reason for the change
 *
 * The accompanying {@link CustomRevisionEntityListener} populates these fields
 * when Envers creates a new revision.
 */
@Entity
@Table(name = "revinfo")
@RevisionEntity(CustomRevisionEntityListener.class)
public class CustomRevisionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "revinfo_seq")
    @SequenceGenerator(name = "revinfo_seq", sequenceName = "revinfo_seq", allocationSize = 1)
    @RevisionNumber
    private int id;

    @RevisionTimestamp
    private long timestamp;

    @Column(name = "username")
    private String username;

    @Column(name = "client_ip")
    private String clientIp;

    @Column(name = "change_reason")
    private String changeReason;

    // ─── Accessors ────────────────────────────────────────────────────────────

    public int getId()                          { return id;           }
    public long getTimestamp()                  { return timestamp;    }

    public Instant getTimestampAsInstant()      { return Instant.ofEpochMilli(timestamp); }

    public String getUsername()                 { return username;     }
    public void   setUsername(String u)         { this.username = u;   }

    public String getClientIp()                 { return clientIp;     }
    public void   setClientIp(String ip)        { this.clientIp = ip;  }

    public String getChangeReason()             { return changeReason;       }
    public void   setChangeReason(String r)     { this.changeReason = r;     }
}
