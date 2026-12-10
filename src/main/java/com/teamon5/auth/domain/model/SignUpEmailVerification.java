package com.teamon5.auth.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * 이메일 소유 확인. 가입 전에는 계정이 없으므로 이메일과 목적(purpose)으로만 묶는다.
 * 아이디 찾기·비밀번호 재설정도 같은 흐름을 목적만 바꿔 쓴다.
 * PENDING(코드 발송) → VERIFIED(토큰 발급) → CONSUMED(가입·재설정에 사용).
 */
public record SignUpEmailVerification(
        String id,
        String email,
        OtpPurpose purpose,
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

    public static SignUpEmailVerification pending(
            String email, OtpPurpose purpose, String codeHash, Instant now, Instant codeExpiresAt
    ) {
        return new SignUpEmailVerification(
                UUID.randomUUID().toString(), email, purpose, codeHash, SignUpEmailVerificationStatus.PENDING,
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
