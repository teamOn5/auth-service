package com.teamon5.auth.domain.model;

import java.time.Instant;
import java.util.UUID;

public final class AuthSession {

    private final String id;
    private final String accountUuid;
    private String accessTokenId;
    private final Instant createdAt;
    private Instant expiresAt;
    private SessionStatus status;
    private Instant revokedAt;

    private AuthSession(
            String id,
            String accountUuid,
            String accessTokenId,
            Instant createdAt,
            Instant expiresAt,
            SessionStatus status,
            Instant revokedAt
    ) {
        this.id = id;
        this.accountUuid = accountUuid;
        this.accessTokenId = accessTokenId;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
        this.status = status;
        this.revokedAt = revokedAt;
    }

    public static AuthSession open(String accountUuid, String accessTokenId, Instant createdAt, Instant expiresAt) {
        return new AuthSession(
                UUID.randomUUID().toString(),
                accountUuid,
                accessTokenId,
                createdAt,
                expiresAt,
                SessionStatus.ACTIVE,
                null
        );
    }

    public static AuthSession restore(
            String id,
            String accountUuid,
            String accessTokenId,
            Instant createdAt,
            Instant expiresAt,
            SessionStatus status,
            Instant revokedAt
    ) {
        return new AuthSession(id, accountUuid, accessTokenId, createdAt, expiresAt, status, revokedAt);
    }

    public void replaceAccessToken(String accessTokenId, Instant expiresAt) {
        this.accessTokenId = accessTokenId;
        this.expiresAt = expiresAt;
    }

    public void revoke(Instant revokedAt) {
        if (this.status == SessionStatus.REVOKED) {
            return;
        }
        this.status = SessionStatus.REVOKED;
        this.revokedAt = revokedAt;
    }

    public boolean activeAt(Instant now) {
        return status == SessionStatus.ACTIVE && expiresAt.isAfter(now);
    }

    public String id() {
        return id;
    }

    public String accountUuid() {
        return accountUuid;
    }

    public String accessTokenId() {
        return accessTokenId;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public SessionStatus status() {
        return status;
    }

    public Instant revokedAt() {
        return revokedAt;
    }
}
