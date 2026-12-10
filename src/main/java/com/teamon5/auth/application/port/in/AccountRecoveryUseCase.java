package com.teamon5.auth.application.port.in;

import java.time.Instant;

/** 로그인하지 않은 사용자가 이메일 인증으로 아이디를 찾거나 비밀번호를 재설정한다. */
public interface AccountRecoveryUseCase {

    CodeIssued requestFindIdCode(String email);

    FoundLoginId findLoginId(String email, String code);

    CodeIssued requestPasswordResetCode(String email);

    ResetVerified verifyPasswordResetCode(String email, String code);

    void resetPassword(String email, String resetToken, String newPassword);

    record CodeIssued(long expiresInSeconds, long resendAfterSeconds) {
    }

    record FoundLoginId(String maskedLoginId, Instant joinedAt) {
    }

    record ResetVerified(String resetToken, long expiresInSeconds) {
    }
}
