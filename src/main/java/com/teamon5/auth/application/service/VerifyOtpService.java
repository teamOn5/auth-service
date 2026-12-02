package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.VerifyOtpUseCase;
import com.teamon5.auth.application.port.out.AccountStatusPort;
import com.teamon5.auth.application.port.out.OutboxPublisherPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountSnapshot;
import com.teamon5.auth.domain.model.Digests;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.springframework.stereotype.Service;

@Service
public class VerifyOtpService implements VerifyOtpUseCase {

    private final AccountStatusPort accountStatusPort;
    private final AuthWriteService authWriteService;
    private final AuthCompensation authCompensation;
    private final OutboxPublisherPort outboxPublisherPort;
    private final Clock clock;

    public VerifyOtpService(
            AccountStatusPort accountStatusPort,
            AuthWriteService authWriteService,
            AuthCompensation authCompensation,
            OutboxPublisherPort outboxPublisherPort,
            Clock clock
    ) {
        this.accountStatusPort = accountStatusPort;
        this.authWriteService = authWriteService;
        this.authCompensation = authCompensation;
        this.outboxPublisherPort = outboxPublisherPort;
        this.clock = clock;
    }

    @Override
    public Result verify(Command command) {
        String email = normalizeEmail(command.email());
        if (isBlank(command.accountUuid()) || command.purpose() == null || !isSixDigits(command.code())) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "otp verify request invalid");
        }
        AccountSnapshot account = accountStatusPort.findByUuid(command.accountUuid().trim())
                .orElseThrow(() -> new BusinessException(AuthErrorCode.ACCOUNT_NOT_FOUND, "account status missing"));
        if (!account.allowsOtp()) {
            throw new BusinessException(AuthErrorCode.ACCOUNT_NOT_ACTIVE, account.status());
        }
        String challengeId = authWriteService.verifyOtp(
                account.accountUuid(), email, command.purpose(), Digests.sha256(command.code())
        );
        try {
            outboxPublisherPort.publishPending();
        } catch (RuntimeException exception) {
            authCompensation.cancelOtp(challengeId, Instant.now(clock));
            throw new BusinessException(AuthErrorCode.AUTH_PUBLISH_FAILED, "otp verify outbox relay failed");
        }
        return new Result(account.accountUuid(), command.purpose());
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

    private static boolean isSixDigits(String code) {
        return code != null && code.length() == 6 && code.chars().allMatch(Character::isDigit);
    }
}
