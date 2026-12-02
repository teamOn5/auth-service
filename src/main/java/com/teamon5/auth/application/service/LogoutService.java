package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.LogoutUseCase;
import com.teamon5.auth.application.port.out.OutboxPublisherPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import org.springframework.stereotype.Service;

@Service
public class LogoutService implements LogoutUseCase {

    private final AuthWriteService authWriteService;
    private final OutboxPublisherPort outboxPublisherPort;

    public LogoutService(AuthWriteService authWriteService, OutboxPublisherPort outboxPublisherPort) {
        this.authWriteService = authWriteService;
        this.outboxPublisherPort = outboxPublisherPort;
    }

    @Override
    public void logout(Command command) {
        if (command.accessToken() == null || command.accessToken().isBlank()) {
            throw new BusinessException(AuthErrorCode.INVALID_ACCESS_TOKEN, "access token blank");
        }
        boolean revoked = authWriteService.logout(command.accessToken());
        if (!revoked) {
            return;
        }
        try {
            outboxPublisherPort.publishPending();
        } catch (RuntimeException exception) {
            throw new BusinessException(AuthErrorCode.AUTH_PUBLISH_FAILED, "logout outbox relay failed");
        }
    }
}
