package com.teamon5.auth.domain.model;

import java.time.Instant;
import java.util.UUID;

public final class OtpChallenge {

    private final String id;
    private final String accountUuid;
    private final String email;
    private final OtpPurpose purpose;
    private final String codeHash;
    private final Instant expiresAt;
    private final Instant createdAt;
    private OtpChallengeStatus status;
    private Instant verifiedAt;
    private Instant cancelledAt;

    private OtpChallenge(
            String id,
            String accountUuid,
            String email,
            OtpPurpose purpose,
            String codeHash,
            Instant expiresAt,
            Instant createdAt,
            OtpChallengeStatus status,
            Instant verifiedAt,
            Instant cancelledAt
    ) {
        this.id = id;
        this.accountUuid = accountUuid;
        this.email = email;
        this.purpose = purpose;
        this.codeHash = codeHash;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
        this.status = status;
        this.verifiedAt = verifiedAt;
        this.cancelledAt = cancelledAt;
    }

    public static OtpChallenge pending(
            String accountUuid,
            String email,
            OtpPurpose purpose,
            String codeHash,
            Instant createdAt,
            Instant expiresAt
    ) {
        return new OtpChallenge(
                UUID.randomUUID().toString(),
                accountUuid,
                email,
                purpose,
                codeHash,
                expiresAt,
                createdAt,
                OtpChallengeStatus.PENDING,
                null,
                null
        );
    }

    public static OtpChallenge restore(
            String id,
            String accountUuid,
            String email,
            OtpPurpose purpose,
            String codeHash,
            Instant expiresAt,
            Instant createdAt,
            OtpChallengeStatus status,
            Instant verifiedAt,
            Instant cancelledAt
    ) {
        return new OtpChallenge(
                id, accountUuid, email, purpose, codeHash, expiresAt, createdAt, status, verifiedAt, cancelledAt
        );
    }

    public boolean matches(String codeHash) {
        return Digests.constantTimeEquals(this.codeHash, codeHash);
    }

    public boolean expired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public void markVerified(Instant verifiedAt) {
        this.status = OtpChallengeStatus.VERIFIED;
        this.verifiedAt = verifiedAt;
    }

    public void cancel(Instant cancelledAt) {
        this.status = OtpChallengeStatus.CANCELLED;
        this.cancelledAt = cancelledAt;
    }

    public String id() {
        return id;
    }

    public String accountUuid() {
        return accountUuid;
    }

    public String email() {
        return email;
    }

    public OtpPurpose purpose() {
        return purpose;
    }

    public String codeHash() {
        return codeHash;
    }

    public Instant expiresAt() {
        return expiresAt;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public OtpChallengeStatus status() {
        return status;
    }

    public Instant verifiedAt() {
        return verifiedAt;
    }

    public Instant cancelledAt() {
        return cancelledAt;
    }
}
