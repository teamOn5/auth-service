package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.LoginUseCase;
import com.teamon5.auth.application.port.out.AccountCredentialPort;
import com.teamon5.auth.application.port.out.OutboxPublisherPort;
import com.teamon5.auth.application.service.AuthWriteService.IssuedLogin;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountSnapshot;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class LoginService implements LoginUseCase {

    private final AccountCredentialPort accountCredentialPort;
    private final AuthWriteService authWriteService;
    private final AuthCompensation authCompensation;
    private final OutboxPublisherPort outboxPublisherPort;
    private final Clock clock;

    public LoginService(
            AccountCredentialPort accountCredentialPort,
            AuthWriteService authWriteService,
            AuthCompensation authCompensation,
            OutboxPublisherPort outboxPublisherPort,
            Clock clock
    ) {
        this.accountCredentialPort = accountCredentialPort;
        this.authWriteService = authWriteService;
        this.authCompensation = authCompensation;
        this.outboxPublisherPort = outboxPublisherPort;
        this.clock = clock;
    }

    @Override
    public Result login(Command command) {
        if (isBlank(command.loginId()) || isBlank(command.rawPassword())) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "login id or password blank");
        }
        AccountSnapshot account = accountCredentialPort.verify(command.loginId(), command.rawPassword())
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_CREDENTIALS, "credential rejected"));
        return openSession(account);
    }

    /** 본인 확인(비밀번호, 소셜 로그인)을 마친 계정의 세션을 연다. */
    Result openSession(AccountSnapshot account) {
        if (!account.allowsLogin()) {
            throw new BusinessException(AuthErrorCode.ACCOUNT_NOT_ACTIVE, account.status());
        }
        IssuedLogin issued = authWriteService.persistLogin(account.accountUuid(), account.role());
        try {
            outboxPublisherPort.publishPending();
        } catch (RuntimeException exception) {
            authCompensation.revokeSession(issued.sessionId(), Instant.now(clock));
            throw new BusinessException(AuthErrorCode.AUTH_PUBLISH_FAILED, "login outbox relay failed");
        }
        return toResult(issued);
    }

    private Result toResult(IssuedLogin issued) {
        Instant now = Instant.now(clock);
        return new Result(
                issued.accountUuid(),
                issued.tokens().accessToken(),
                issued.tokens().refreshToken(),
                secondsUntil(now, issued.tokens().accessExpiresAt()),
                secondsUntil(now, issued.tokens().refreshExpiresAt()),
                issued.role()
        );
    }

    private static long secondsUntil(Instant now, Instant expiresAt) {
        return Math.max(0, Duration.between(now, expiresAt).getSeconds());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
