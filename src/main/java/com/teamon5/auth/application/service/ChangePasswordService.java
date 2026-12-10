package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.ChangePasswordUseCase;
import com.teamon5.auth.application.port.out.AccountRecoveryPort;
import com.teamon5.auth.application.port.out.SessionStore;
import com.teamon5.auth.application.port.out.TokenProviderPort;
import com.teamon5.auth.application.port.out.TokenProviderPort.AccessClaims;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AuthSession;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class ChangePasswordService implements ChangePasswordUseCase {

    private final TokenProviderPort tokenProviderPort;
    private final SessionStore sessionStore;
    private final AccountRecoveryPort accountRecoveryPort;
    private final PasswordChangeSupport passwordChangeSupport;
    private final Clock clock;

    public ChangePasswordService(
            TokenProviderPort tokenProviderPort,
            SessionStore sessionStore,
            AccountRecoveryPort accountRecoveryPort,
            PasswordChangeSupport passwordChangeSupport,
            Clock clock
    ) {
        this.tokenProviderPort = tokenProviderPort;
        this.sessionStore = sessionStore;
        this.accountRecoveryPort = accountRecoveryPort;
        this.passwordChangeSupport = passwordChangeSupport;
        this.clock = clock;
    }

    @Override
    public void change(Command command) {
        passwordChangeSupport.validate("newPassword", command.newPassword());
        if (command.currentPassword() == null || command.currentPassword().isEmpty()) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "current password missing");
        }
        AuthSession session = currentSession(command.accessToken());
        if (!accountRecoveryPort.passwordMatches(session.accountUuid(), command.currentPassword())) {
            throw new BusinessException(AuthErrorCode.CURRENT_PASSWORD_MISMATCH, "current password mismatch");
        }
        if (command.currentPassword().equals(command.newPassword())) {
            throw new BusinessException(AuthErrorCode.PASSWORD_UNCHANGED, "new password equals current");
        }
        accountRecoveryPort.changePassword(session.accountUuid(), command.newPassword());
        passwordChangeSupport.revokeSessions(session.accountUuid(), session.id());
    }

    /** 필터가 이미 확인한 토큰이지만, 남길 세션을 알아야 하므로 다시 찾는다. */
    private AuthSession currentSession(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new BusinessException(AuthErrorCode.INVALID_ACCESS_TOKEN, "access token blank");
        }
        AccessClaims claims = tokenProviderPort.parseAccess(accessToken);
        AuthSession session = sessionStore.findByAccessTokenId(claims.tokenId())
                .filter(found -> found.accountUuid().equals(claims.accountUuid()))
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_ACCESS_TOKEN, "session missing"));
        if (!session.activeAt(Instant.now(clock))) {
            throw new BusinessException(AuthErrorCode.TOKEN_REVOKED, "session inactive");
        }
        return session;
    }
}
