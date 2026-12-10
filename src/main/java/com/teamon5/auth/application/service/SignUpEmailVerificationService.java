package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.SignUpEmailVerificationUseCase;
import com.teamon5.auth.application.port.out.AccountRegistrationPort;
import com.teamon5.auth.application.port.out.MailSenderPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.Digests;
import com.teamon5.auth.domain.model.OtpPurpose;
import com.teamon5.auth.domain.model.SignUpEmailVerification;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
public class SignUpEmailVerificationService implements SignUpEmailVerificationUseCase {

    private static final int OTP_BOUND = 1_000_000;
    private static final int TOKEN_BYTES = 32;

    private final SignUpVerificationWriter writer;
    private final MailSenderPort mailSenderPort;
    private final AccountRegistrationPort accountRegistrationPort;
    private final VerificationProperties properties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public SignUpEmailVerificationService(
            SignUpVerificationWriter writer,
            MailSenderPort mailSenderPort,
            AccountRegistrationPort accountRegistrationPort,
            VerificationProperties properties,
            Clock clock
    ) {
        this.writer = writer;
        this.mailSenderPort = mailSenderPort;
        this.accountRegistrationPort = accountRegistrationPort;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public CodeIssued requestCode(String email) {
        String normalized = normalizeEmail(email);
        if (accountRegistrationPort.emailRegistered(normalized)) {
            throw new BusinessException(AuthErrorCode.DUPLICATE_EMAIL, "email in use");
        }
        String rawCode = String.format(Locale.ROOT, "%06d", secureRandom.nextInt(OTP_BOUND));
        Instant now = Instant.now(clock);
        SignUpEmailVerification saved = writer.issue(SignUpEmailVerification.pending(
                normalized, Digests.sha256(rawCode), now, now.plus(properties.otpTtl())
        ));
        try {
            mailSenderPort.sendOtp(normalized, OtpPurpose.SIGN_UP, rawCode);
        } catch (RuntimeException exception) {
            writer.cancel(saved.id(), Instant.now(clock));
            if (exception instanceof BusinessException businessException) {
                throw businessException;
            }
            throw new BusinessException(AuthErrorCode.MAIL_SEND_FAILED, "signup mail failed");
        }
        return new CodeIssued(properties.otpTtl().toSeconds(), properties.resendCooldown().toSeconds());
    }

    @Override
    public Verified verifyCode(String email, String code) {
        String normalized = normalizeEmail(email);
        if (!isSixDigits(code)) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "signup code format");
        }
        String token = newToken();
        writer.verify(normalized, Digests.sha256(code), Digests.sha256(token), Instant.now(clock));
        return new Verified(token, properties.signupTokenTtl().toSeconds());
    }

    static String normalizeEmail(String email) {
        String trimmed = email == null ? "" : email.trim();
        if (trimmed.isEmpty() || trimmed.length() > 254 || trimmed.contains(" ") || !trimmed.contains("@")) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "email format");
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean isSixDigits(String code) {
        return code != null && code.length() == 6 && code.chars().allMatch(Character::isDigit);
    }
}
