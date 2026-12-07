package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.RefreshTokenUseCase;
import com.teamon5.auth.application.port.out.AccountStatusPort;
import com.teamon5.auth.application.port.out.OutboxPublisherPort;
import com.teamon5.auth.application.port.out.TokenProviderPort;
import com.teamon5.auth.application.service.AuthWriteService.IssuedLogin;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountSnapshot;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class RefreshTokenService implements RefreshTokenUseCase {

    private final AuthWriteService authWriteService;
    private final AccountStatusPort accountStatusPort;
    private final TokenProviderPort tokenProviderPort;
    private final AuthCompensation authCompensation;
    private final OutboxPublisherPort outboxPublisherPort;
    private final Clock clock;

    public RefreshTokenService(
            AuthWriteService authWriteService,
            AccountStatusPort accountStatusPort,
            TokenProviderPort tokenProviderPort,
            AuthCompensation authCompensation,
            OutboxPublisherPort outboxPublisherPort,
            Clock clock
    ) {
        this.authWriteService = authWriteService;
        this.accountStatusPort = accountStatusPort;
        this.tokenProviderPort = tokenProviderPort;
        this.authCompensation = authCompensation;
        this.outboxPublisherPort = outboxPublisherPort;
        this.clock = clock;
    }

    @Override
    public Result refresh(Command command) {
        if (command.refreshToken() == null || command.refreshToken().isBlank()) {
            throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN, "refresh token blank");
        }
        // 계정 조회는 트랜잭션 밖에서 한다. 서명·만료가 틀린 토큰은 여기서 먼저 거절된다.
        String accountUuid = tokenProviderPort.parseRefresh(command.refreshToken()).accountUuid();
        AccountSnapshot account = accountStatusPort.findByUuid(accountUuid).orElse(null);
        IssuedLogin issued = authWriteService.rotate(command.refreshToken(), account);
        try {
            outboxPublisherPort.publishPending();
        } catch (RuntimeException exception) {
            authCompensation.revokeSession(issued.sessionId(), Instant.now(clock));
            throw new BusinessException(AuthErrorCode.AUTH_PUBLISH_FAILED, "refresh outbox relay failed");
        }
        Instant now = Instant.now(clock);
        return new Result(
                issued.accountUuid(),
                issued.tokens().accessToken(),
                issued.tokens().refreshToken(),
                Math.max(0, Duration.between(now, issued.tokens().accessExpiresAt()).getSeconds()),
                Math.max(0, Duration.between(now, issued.tokens().refreshExpiresAt()).getSeconds()),
                issued.role()
        );
    }
}
