package com.teamon5.auth.adaptor.out.persistence;

import com.teamon5.auth.domain.model.OtpPurpose;
import com.teamon5.auth.domain.model.SignUpEmailVerification;
import com.teamon5.auth.domain.model.SignUpEmailVerificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "signup_email_verification")
public class SignUpEmailVerificationEntity {

    @Id
    @Column(name = "id", nullable = false, length = 36)
    private String id;

    @Column(name = "email", nullable = false, length = 254)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, length = 20)
    private OtpPurpose purpose;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private SignUpEmailVerificationStatus status;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "code_expires_at", nullable = false)
    private Instant codeExpiresAt;

    @Column(name = "token_hash", length = 64)
    private String tokenHash;

    @Column(name = "token_expires_at")
    private Instant tokenExpiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    protected SignUpEmailVerificationEntity() {
    }

    static SignUpEmailVerificationEntity from(SignUpEmailVerification v) {
        SignUpEmailVerificationEntity entity = new SignUpEmailVerificationEntity();
        entity.id = v.id();
        entity.email = v.email();
        entity.purpose = v.purpose();
        entity.codeHash = v.codeHash();
        entity.status = v.status();
        entity.failedAttempts = v.failedAttempts();
        entity.codeExpiresAt = v.codeExpiresAt();
        entity.tokenHash = v.tokenHash();
        entity.tokenExpiresAt = v.tokenExpiresAt();
        entity.createdAt = v.createdAt();
        entity.verifiedAt = v.verifiedAt();
        entity.consumedAt = v.consumedAt();
        return entity;
    }

    SignUpEmailVerification toDomain() {
        return new SignUpEmailVerification(
                id, email, purpose, codeHash, status, failedAttempts, codeExpiresAt,
                tokenHash, tokenExpiresAt, createdAt, verifiedAt, consumedAt
        );
    }

    void cancel() {
        this.status = SignUpEmailVerificationStatus.CANCELLED;
    }

    int recordFailure() {
        return ++failedAttempts;
    }

    void markVerified(String tokenHash, Instant tokenExpiresAt, Instant verifiedAt) {
        this.status = SignUpEmailVerificationStatus.VERIFIED;
        this.tokenHash = tokenHash;
        this.tokenExpiresAt = tokenExpiresAt;
        this.verifiedAt = verifiedAt;
    }

    public SignUpEmailVerificationStatus getStatus() {
        return status;
    }

    public String getEmail() {
        return email;
    }
}
