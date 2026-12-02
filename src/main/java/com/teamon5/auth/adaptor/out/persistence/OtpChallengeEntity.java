package com.teamon5.auth.adaptor.out.persistence;

import com.teamon5.auth.domain.model.OtpChallengeStatus;
import com.teamon5.auth.domain.model.OtpPurpose;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "otp_challenge")
public class OtpChallengeEntity {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "account_uuid", nullable = false, length = 36)
    private String accountUuid;

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, length = 30)
    private OtpPurpose purpose;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private OtpChallengeStatus status;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    protected OtpChallengeEntity() {
    }

    public OtpChallengeEntity(
            String id,
            String accountUuid,
            String email,
            OtpPurpose purpose,
            String codeHash,
            OtpChallengeStatus status,
            Instant expiresAt,
            Instant createdAt,
            Instant verifiedAt,
            Instant cancelledAt
    ) {
        this.id = id;
        this.accountUuid = accountUuid;
        this.email = email;
        this.purpose = purpose;
        this.codeHash = codeHash;
        this.status = status;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
        this.verifiedAt = verifiedAt;
        this.cancelledAt = cancelledAt;
    }

    public void cancel(Instant cancelledAt) {
        this.status = OtpChallengeStatus.CANCELLED;
        this.cancelledAt = cancelledAt;
    }

    public void markVerified(Instant verifiedAt) {
        this.status = OtpChallengeStatus.VERIFIED;
        this.verifiedAt = verifiedAt;
    }

    public String getId() {
        return id;
    }

    public String getAccountUuid() {
        return accountUuid;
    }

    public String getEmail() {
        return email;
    }

    public OtpPurpose getPurpose() {
        return purpose;
    }

    public String getCodeHash() {
        return codeHash;
    }

    public OtpChallengeStatus getStatus() {
        return status;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getVerifiedAt() {
        return verifiedAt;
    }

    public Instant getCancelledAt() {
        return cancelledAt;
    }
}
