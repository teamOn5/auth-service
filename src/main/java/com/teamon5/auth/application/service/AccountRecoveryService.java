package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.AccountRecoveryUseCase;
import com.teamon5.auth.application.port.out.AccountRecoveryPort;
import com.teamon5.auth.application.port.out.AccountRecoveryPort.RecoverableAccount;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.Digests;
import com.teamon5.auth.domain.model.OtpPurpose;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class AccountRecoveryService implements AccountRecoveryUseCase {

    private static final int MIN_VISIBLE_LOGIN_ID = 2;

    private final EmailVerificationCodes codes;
    private final SignUpVerificationWriter verificationWriter;
    private final AccountRecoveryPort accountRecoveryPort;
    private final PasswordChangeSupport passwordChangeSupport;
    private final SocialAccountGuard socialAccountGuard;
    private final VerificationProperties properties;
    private final Clock clock;

    public AccountRecoveryService(
            EmailVerificationCodes codes,
            SignUpVerificationWriter verificationWriter,
            AccountRecoveryPort accountRecoveryPort,
            PasswordChangeSupport passwordChangeSupport,
            SocialAccountGuard socialAccountGuard,
            VerificationProperties properties,
            Clock clock
    ) {
        this.codes = codes;
        this.verificationWriter = verificationWriter;
        this.accountRecoveryPort = accountRecoveryPort;
        this.passwordChangeSupport = passwordChangeSupport;
        this.socialAccountGuard = socialAccountGuard;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public CodeIssued requestFindIdCode(String email) {
        return sendCode(email, OtpPurpose.FIND_ID);
    }

    @Override
    public FoundLoginId findLoginId(String email, String code) {
        String normalized = EmailVerificationCodes.normalizeEmail(email);
        // 코드를 확인하면 VERIFIED 로 바뀌어 같은 코드로 다시 조회할 수 없다. 함께 만든 토큰은 쓰지 않는다.
        codes.verify(normalized, OtpPurpose.FIND_ID, code);
        RecoverableAccount account = requireAccount(normalized);
        return new FoundLoginId(maskLoginId(account.loginId()), account.createdAt());
    }

    @Override
    public CodeIssued requestPasswordResetCode(String email) {
        return sendCode(email, OtpPurpose.RESET_PASSWORD);
    }

    @Override
    public ResetVerified verifyPasswordResetCode(String email, String code) {
        String token = codes.verify(EmailVerificationCodes.normalizeEmail(email), OtpPurpose.RESET_PASSWORD, code);
        return new ResetVerified(token, properties.signupTokenTtl().toSeconds());
    }

    @Override
    public void resetPassword(String email, String resetToken, String newPassword) {
        passwordChangeSupport.validate("newPassword", newPassword);
        if (resetToken == null || resetToken.isBlank()) {
            throw new BusinessException(AuthErrorCode.EMAIL_NOT_VERIFIED, "reset token missing");
        }
        String normalized = EmailVerificationCodes.normalizeEmail(email);
        // 토큰을 먼저 소비해 같은 토큰으로 동시에 두 번 재설정하지 못하게 한다.
        String verificationId = verificationWriter.consume(
                Digests.sha256(resetToken.trim()), normalized, OtpPurpose.RESET_PASSWORD, Instant.now(clock)
        );
        RecoverableAccount account;
        try {
            account = requireAccount(normalized);
            accountRecoveryPort.changePassword(account.accountUuid(), newPassword);
        } catch (RuntimeException exception) {
            verificationWriter.release(verificationId);
            throw exception;
        }
        passwordChangeSupport.revokeSessions(account.accountUuid(), null);
    }

    private CodeIssued sendCode(String email, OtpPurpose purpose) {
        String normalized = EmailVerificationCodes.normalizeEmail(email);
        socialAccountGuard.rejectSocialSignUpAccount(requireAccount(normalized).accountUuid());
        codes.send(normalized, purpose);
        return new CodeIssued(properties.otpTtl().toSeconds(), properties.resendCooldown().toSeconds());
    }

    private RecoverableAccount requireAccount(String email) {
        return accountRecoveryPort.findActiveByEmail(email)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.ACCOUNT_NOT_FOUND, "no active account for email"));
    }

    /** 앞쪽 절반(최소 2자)만 보여 준다. 아이디는 4자 이상이므로 최소 2자는 가려진다. */
    static String maskLoginId(String loginId) {
        int visible = Math.min(loginId.length(), Math.max(MIN_VISIBLE_LOGIN_ID, loginId.length() / 2));
        return loginId.substring(0, visible) + "*".repeat(loginId.length() - visible);
    }
}
