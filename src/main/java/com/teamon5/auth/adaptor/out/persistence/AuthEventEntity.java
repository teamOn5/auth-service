package com.teamon5.auth.adaptor.out.persistence;

import com.teamon5.auth.domain.model.AuthEventType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "auth_event")
public class AuthEventEntity {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "account_uuid", nullable = false, length = 36)
    private String accountUuid;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 40)
    private AuthEventType eventType;

    @Column(name = "reference_id", length = 36)
    private String referenceId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected AuthEventEntity() {
    }

    public AuthEventEntity(
            String id,
            String accountUuid,
            AuthEventType eventType,
            String referenceId,
            Instant occurredAt
    ) {
        this.id = id;
        this.accountUuid = accountUuid;
        this.eventType = eventType;
        this.referenceId = referenceId;
        this.occurredAt = occurredAt;
    }

    public String getId() {
        return id;
    }

    public String getAccountUuid() {
        return accountUuid;
    }

    public AuthEventType getEventType() {
        return eventType;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
