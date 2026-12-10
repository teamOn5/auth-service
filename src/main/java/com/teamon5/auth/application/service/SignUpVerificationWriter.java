package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.SignUpVerificationStore;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.OtpPurpose;
import com.teamon5.auth.domain.model.SignUpEmailVerification;
import com.teamon5.auth.domain.model.SignUpEmailVerificationStatus;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 이메일 인증(가입·아이디 찾기·비밀번호 재설정)의 쓰기 트랜잭션. 메일 발송은 트랜잭션 밖에서 한다. */
@Service
public class SignUpVerificationWriter {

    private final SignUpVerificationStore store;
    private final VerificationProperties properties;

    public SignUpVerificationWriter(SignUpVerificationStore store, VerificationProperties properties) {
        this.store = store;
        this.properties = properties;
    }

    @Transactional
    public SignUpEmailVerification issue(SignUpEmailVerification verification) {
        Instant now = verification.createdAt();
        store.findLatest(verification.email(), verification.purpose())
                .filter(latest -> latest.createdAt().plus(properties.resendCooldown()).isAfter(now))
                .ifPresent(latest -> {
                    throw new BusinessException(AuthErrorCode.OTP_RESEND_TOO_SOON, "signup code cooldown");
                });
        store.cancelPending(verification.email(), verification.purpose(), now);
        store.save(verification);
        return verification;
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public void verify(String email, OtpPurpose purpose, String codeHash, String tokenHash, Instant now) {
        SignUpEmailVerification pending = store.findLatestPending(email, purpose)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.OTP_NOT_FOUND, "signup code missing"));
        if (pending.codeExpired(now)) {
            store.cancel(pending.id(), now);
            throw new BusinessException(AuthErrorCode.OTP_EXPIRED, "signup code expired");
        }
        if (!pending.codeMatches(codeHash)) {
            int failures = store.recordFailure(pending.id());
            if (failures >= properties.maxAttempts()) {
                store.cancel(pending.id(), now);
                throw new BusinessException(AuthErrorCode.OTP_ATTEMPTS_EXCEEDED, "signup code attempts exceeded");
            }
            throw new BusinessException(AuthErrorCode.OTP_INVALID, "signup code mismatch");
        }
        store.markVerified(pending.id(), tokenHash, now.plus(properties.signupTokenTtl()), now);
    }

    @Transactional
    public String consume(String tokenHash, String email, OtpPurpose purpose, Instant now) {
        SignUpEmailVerification verification = store.findByTokenHash(tokenHash)
                .filter(found -> found.status() == SignUpEmailVerificationStatus.VERIFIED)
                .filter(found -> found.email().equals(email))
                .filter(found -> found.purpose() == purpose)
                .filter(found -> !found.tokenExpired(now))
                .orElseThrow(() -> new BusinessException(AuthErrorCode.EMAIL_NOT_VERIFIED, "signup token invalid"));
        if (!store.consume(verification.id(), now)) {
            throw new BusinessException(AuthErrorCode.EMAIL_NOT_VERIFIED, "signup token already used");
        }
        return verification.id();
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void release(String id) {
        store.release(id);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void cancel(String id, Instant now) {
        store.cancel(id, now);
    }
}
