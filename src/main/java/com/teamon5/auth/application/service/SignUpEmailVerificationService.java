package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.SignUpEmailVerificationUseCase;
import com.teamon5.auth.application.port.out.AccountRegistrationPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.OtpPurpose;
import org.springframework.stereotype.Service;

@Service
public class SignUpEmailVerificationService implements SignUpEmailVerificationUseCase {

    private final EmailVerificationCodes codes;
    private final AccountRegistrationPort accountRegistrationPort;
    private final VerificationProperties properties;
    private final SocialAccountGuard socialAccountGuard;

    public SignUpEmailVerificationService(
            EmailVerificationCodes codes,
            AccountRegistrationPort accountRegistrationPort,
            VerificationProperties properties,
            SocialAccountGuard socialAccountGuard
    ) {
        this.codes = codes;
        this.accountRegistrationPort = accountRegistrationPort;
        this.properties = properties;
        this.socialAccountGuard = socialAccountGuard;
    }

    @Override
    public CodeIssued requestCode(String email) {
        String normalized = EmailVerificationCodes.normalizeEmail(email);
        if (accountRegistrationPort.emailRegistered(normalized)) {
            socialAccountGuard.rejectSocialSignUp(normalized);
            throw new BusinessException(AuthErrorCode.DUPLICATE_EMAIL, "email in use");
        }
        codes.send(normalized, OtpPurpose.SIGN_UP);
        return new CodeIssued(properties.otpTtl().toSeconds(), properties.resendCooldown().toSeconds());
    }

    @Override
    public Verified verifyCode(String email, String code) {
        String token = codes.verify(EmailVerificationCodes.normalizeEmail(email), OtpPurpose.SIGN_UP, code);
        return new Verified(token, properties.signupTokenTtl().toSeconds());
    }
}
