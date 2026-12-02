package com.teamon5.auth.adaptor.out.persistence;

import com.teamon5.auth.domain.model.SessionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "auth_session")
public class AuthSessionEntity {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "account_uuid", nullable = false, length = 36)
    private String accountUuid;

    @Column(name = "access_token_id", nullable = false, length = 36)
    private String accessTokenId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SessionStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected AuthSessionEntity() {
    }

    public AuthSessionEntity(
            String id,
            String accountUuid,
            String accessTokenId,
            SessionStatus status,
            Instant expiresAt,
            Instant revokedAt,
            Instant createdAt
    ) {
        this.id = id;
        this.accountUuid = accountUuid;
        this.accessTokenId = accessTokenId;
        this.status = status;
        this.expiresAt = expiresAt;
        this.revokedAt = revokedAt;
        this.createdAt = createdAt;
    }

    public void replaceAccessToken(String accessTokenId, Instant expiresAt) {
        this.accessTokenId = accessTokenId;
        this.expiresAt = expiresAt;
    }

    public void revoke(Instant revokedAt) {
        this.status = SessionStatus.REVOKED;
        this.revokedAt = revokedAt;
    }

    public String getId() {
        return id;
    }

    public String getAccountUuid() {
        return accountUuid;
    }

    public String getAccessTokenId() {
        return accessTokenId;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
