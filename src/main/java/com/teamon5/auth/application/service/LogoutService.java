package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.LogoutUseCase;
import com.teamon5.auth.application.port.out.AccessTokenRevocationPort;
import com.teamon5.auth.application.port.out.OutboxPublisherPort;
import com.teamon5.auth.application.service.AuthWriteService.LogoutOutcome;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import org.springframework.stereotype.Service;

@Service
public class LogoutService implements LogoutUseCase {

    private final AuthWriteService authWriteService;
    private final AccessTokenRevocationPort accessTokenRevocationPort;
    private final OutboxPublisherPort outboxPublisherPort;

    public LogoutService(
            AuthWriteService authWriteService,
            AccessTokenRevocationPort accessTokenRevocationPort,
            OutboxPublisherPort outboxPublisherPort
    ) {
        this.authWriteService = authWriteService;
        this.accessTokenRevocationPort = accessTokenRevocationPort;
        this.outboxPublisherPort = outboxPublisherPort;
    }

    @Override
    public void logout(Command command) {
        if (command.accessToken() == null || command.accessToken().isBlank()) {
            throw new BusinessException(AuthErrorCode.INVALID_ACCESS_TOKEN, "access token blank");
        }
        // 세션 폐기를 먼저 커밋하고, 그 뒤 gateway 가 보는 블랙리스트에 jti 를 남긴다.
        LogoutOutcome outcome = authWriteService.logout(command.accessToken());
        try {
            accessTokenRevocationPort.revoke(outcome.accessTokenId());
        } catch (RuntimeException exception) {
            throw new BusinessException(AuthErrorCode.TOKEN_REVOCATION_FAILED, "access token revocation write failed");
        }
        if (!outcome.revokedNow()) {
            return;
        }
        try {
            outboxPublisherPort.publishPending();
        } catch (RuntimeException exception) {
            throw new BusinessException(AuthErrorCode.AUTH_PUBLISH_FAILED, "logout outbox relay failed");
        }
    }
}
