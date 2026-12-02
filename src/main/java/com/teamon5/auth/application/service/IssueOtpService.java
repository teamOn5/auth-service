package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.IssueOtpUseCase;
import com.teamon5.auth.application.port.out.AccountStatusPort;
import com.teamon5.auth.application.port.out.MailSenderPort;
import com.teamon5.auth.application.port.out.OutboxPublisherPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountSnapshot;
import com.teamon5.auth.domain.model.Digests;
import com.teamon5.auth.domain.model.OtpChallenge;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
public class IssueOtpService implements IssueOtpUseCase {

    private static final int OTP_BOUND = 1_000_000;

    private final AccountStatusPort accountStatusPort;
    private final AuthWriteService authWriteService;
    private final AuthCompensation authCompensation;
    private final MailSenderPort mailSenderPort;
    private final OutboxPublisherPort outboxPublisherPort;
    private final VerificationProperties verificationProperties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public IssueOtpService(
            AccountStatusPort accountStatusPort,
            AuthWriteService authWriteService,
            AuthCompensation authCompensation,
            MailSenderPort mailSenderPort,
            OutboxPublisherPort outboxPublisherPort,
            VerificationProperties verificationProperties,
            Clock clock
    ) {
        this.accountStatusPort = accountStatusPort;
        this.authWriteService = authWriteService;
        this.authCompensation = authCompensation;
        this.mailSenderPort = mailSenderPort;
        this.outboxPublisherPort = outboxPublisherPort;
        this.verificationProperties = verificationProperties;
        this.clock = clock;
    }

    @Override
    public void issue(Command command) {
        String email = normalizeEmail(command.email());
        if (isBlank(command.accountUuid()) || command.purpose() == null) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "otp request missing");
        }
        AccountSnapshot account = accountStatusPort.findByUuid(command.accountUuid().trim())
                .orElseThrow(() -> new BusinessException(AuthErrorCode.ACCOUNT_NOT_FOUND, "account status missing"));
        if (!account.allowsOtp()) {
            throw new BusinessException(AuthErrorCode.ACCOUNT_NOT_ACTIVE, account.status());
        }
        String rawCode = String.format(Locale.ROOT, "%06d", secureRandom.nextInt(OTP_BOUND));
        Instant now = Instant.now(clock);
        OtpChallenge challenge = OtpChallenge.pending(
                account.accountUuid(),
                email,
                command.purpose(),
                Digests.sha256(rawCode),
                now,
                now.plus(verificationProperties.otpTtl())
        );
        OtpChallenge saved = authWriteService.issueOtp(challenge);
        try {
            mailSenderPort.sendOtp(email, command.purpose(), rawCode);
        } catch (RuntimeException exception) {
            authCompensation.cancelOtp(saved.id(), Instant.now(clock));
            if (exception instanceof BusinessException businessException) {
                throw businessException;
            }
            throw new BusinessException(AuthErrorCode.MAIL_SEND_FAILED, "otp mail failed");
        }
        try {
            outboxPublisherPort.publishPending();
        } catch (RuntimeException exception) {
            authCompensation.cancelOtp(saved.id(), Instant.now(clock));
            throw new BusinessException(AuthErrorCode.AUTH_PUBLISH_FAILED, "otp outbox relay failed");
        }
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "email invalid");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
