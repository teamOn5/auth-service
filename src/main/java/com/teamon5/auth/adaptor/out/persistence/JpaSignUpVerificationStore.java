package com.teamon5.auth.adaptor.out.persistence;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.SignUpVerificationStore;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.OtpPurpose;
import com.teamon5.auth.domain.model.SignUpEmailVerification;
import com.teamon5.auth.domain.model.SignUpEmailVerificationStatus;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaSignUpVerificationStore implements SignUpVerificationStore {

    private final SignUpEmailVerificationJpaRepository verifications;

    public JpaSignUpVerificationStore(SignUpEmailVerificationJpaRepository verifications) {
        this.verifications = verifications;
    }

    @Override
    public void save(SignUpEmailVerification verification) {
        verifications.save(SignUpEmailVerificationEntity.from(verification));
    }

    @Override
    public Optional<SignUpEmailVerification> findLatest(String email, OtpPurpose purpose) {
        return verifications.findFirstByEmailAndPurposeOrderByCreatedAtDesc(email, purpose)
                .map(SignUpEmailVerificationEntity::toDomain);
    }

    @Override
    public Optional<SignUpEmailVerification> findLatestPending(String email, OtpPurpose purpose) {
        return verifications.findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(
                        email, purpose, SignUpEmailVerificationStatus.PENDING)
                .map(SignUpEmailVerificationEntity::toDomain);
    }

    @Override
    public Optional<SignUpEmailVerification> findByTokenHash(String tokenHash) {
        return verifications.findByTokenHash(tokenHash).map(SignUpEmailVerificationEntity::toDomain);
    }

    @Override
    @Transactional
    public void cancelPending(String email, OtpPurpose purpose, Instant cancelledAt) {
        verifications.findByEmailAndPurposeAndStatus(email, purpose, SignUpEmailVerificationStatus.PENDING)
                .forEach(SignUpEmailVerificationEntity::cancel);
    }

    @Override
    @Transactional
    public void cancel(String id, Instant cancelledAt) {
        verifications.findById(id).ifPresent(SignUpEmailVerificationEntity::cancel);
    }

    @Override
    @Transactional
    public int recordFailure(String id) {
        return verifications.findById(id)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.OTP_NOT_FOUND, "signup code missing"))
                .recordFailure();
    }

    @Override
    @Transactional
    public void markVerified(String id, String tokenHash, Instant tokenExpiresAt, Instant verifiedAt) {
        verifications.findById(id)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.OTP_NOT_FOUND, "signup code missing"))
                .markVerified(tokenHash, tokenExpiresAt, verifiedAt);
    }

    @Override
    @Transactional
    public boolean consume(String id, Instant consumedAt) {
        return verifications.changeStatus(
                id, SignUpEmailVerificationStatus.VERIFIED, SignUpEmailVerificationStatus.CONSUMED, consumedAt
        ) == 1;
    }

    @Override
    @Transactional
    public void release(String id) {
        verifications.changeStatus(
                id, SignUpEmailVerificationStatus.CONSUMED, SignUpEmailVerificationStatus.VERIFIED, null
        );
    }
}
