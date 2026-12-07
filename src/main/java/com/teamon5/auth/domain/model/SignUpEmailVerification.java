package com.teamon5.auth.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * 가입 전 이메일 소유 확인. 계정이 아직 없으므로 이메일로만 묶는다.
 * PENDING(코드 발송) → VERIFIED(가입 토큰 발급) → CONSUMED(가입에 사용).
 */
public record SignUpEmailVerification(
        String id,
        String email,
        String codeHash,
        SignUpEmailVerificationStatus status,
        int failedAttempts,
        Instant codeExpiresAt,
        String tokenHash,
        Instant tokenExpiresAt,
        Instant createdAt,
        Instant verifiedAt,
        Instant consumedAt
) {

    public static SignUpEmailVerification pending(String email, String codeHash, Instant now, Instant codeExpiresAt) {
        return new SignUpEmailVerification(
                UUID.randomUUID().toString(), email, codeHash, SignUpEmailVerificationStatus.PENDING,
                0, codeExpiresAt, null, null, now, null, null
        );
    }

    public boolean codeMatches(String codeHash) {
        return Digests.constantTimeEquals(this.codeHash, codeHash);
    }

    public boolean codeExpired(Instant now) {
        return !codeExpiresAt.isAfter(now);
    }

    public boolean tokenExpired(Instant now) {
        return tokenExpiresAt == null || !tokenExpiresAt.isAfter(now);
    }
}
