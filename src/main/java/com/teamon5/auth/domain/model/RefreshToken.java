package com.teamon5.auth.domain.model;

import java.time.Instant;

public final class RefreshToken {

    private final String id;
    private final String sessionId;
    private final String accountUuid;
    private final String tokenHash;
    private final Instant expiresAt;
    private final Instant createdAt;
    private TokenStatus status;
    private Instant revokedAt;

    private RefreshToken(
            String id,
            String sessionId,
            String accountUuid,
            String tokenHash,
            Instant expiresAt,
            Instant createdAt,
            TokenStatus status,
            Instant revokedAt
    ) {
        this.id = id;
        this.sessionId = sessionId;
        this.accountUuid = accountUuid;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
        this.status = status;
        this.revokedAt = revokedAt;
    }

    public static RefreshToken issue(
            String id,
            String sessionId,
            String accountUuid,
            String tokenHash,
            Instant expiresAt,
            Instant createdAt
    ) {
        return new RefreshToken(id, sessionId, accountUuid, tokenHash, expiresAt, createdAt, TokenStatus.ACTIVE, null);
    }

    public static RefreshToken restore(
            String id,
            String sessionId,
            String accountUuid,
            String tokenHash,
            Instant expiresAt,
            Instant createdAt,
            TokenStatus status,
            Instant revokedAt
    ) {
        return new RefreshToken(id, sessionId, accountUuid, tokenHash, expiresAt, createdAt, status, revokedAt);
    }

    public void revoke(Instant revokedAt) {
        if (this.status == TokenStatus.REVOKED) {
            return;
        }
        this.status = TokenStatus.REVOKED;
        this.revokedAt = revokedAt;
    }

    public boolean revoked() {
        return status == TokenStatus.REVOKED;
    }

    public String id() {
        return id;
    }

    public String sessionId() {
        return sessionId;
    }

    public String accountUuid() {
        return accountUuid;
    }

    public String tokenHash() {
        return tokenHash;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public TokenStatus status() {
        return status;
    }

    public Instant revokedAt() {
        return revokedAt;
    }
}
