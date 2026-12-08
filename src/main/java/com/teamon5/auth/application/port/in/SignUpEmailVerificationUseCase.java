package com.teamon5.auth.application.port.in;

public interface SignUpEmailVerificationUseCase {

    CodeIssued requestCode(String email);

    Verified verifyCode(String email, String code);

    record CodeIssued(long expiresInSeconds, long resendAfterSeconds) {
    }

    record Verified(String verificationToken, long expiresInSeconds) {
    }
}
