package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.ChangePasswordUseCase;
import com.teamon5.auth.application.port.out.AccountRecoveryPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AuthSession;
import org.springframework.stereotype.Service;

@Service
public class ChangePasswordService implements ChangePasswordUseCase {

    private final ActiveSessionFinder activeSessionFinder;
    private final AccountRecoveryPort accountRecoveryPort;
    private final PasswordChangeSupport passwordChangeSupport;

    public ChangePasswordService(
            ActiveSessionFinder activeSessionFinder,
            AccountRecoveryPort accountRecoveryPort,
            PasswordChangeSupport passwordChangeSupport
    ) {
        this.activeSessionFinder = activeSessionFinder;
        this.accountRecoveryPort = accountRecoveryPort;
        this.passwordChangeSupport = passwordChangeSupport;
    }

    @Override
    public void change(Command command) {
        passwordChangeSupport.validate("newPassword", command.newPassword());
        if (command.currentPassword() == null || command.currentPassword().isEmpty()) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "current password missing");
        }
        // 변경을 요청한 기기의 세션만 남겨야 하므로 지금 세션을 찾는다.
        AuthSession session = activeSessionFinder.find(command.accessToken());
        if (!accountRecoveryPort.passwordMatches(session.accountUuid(), command.currentPassword())) {
            throw new BusinessException(AuthErrorCode.CURRENT_PASSWORD_MISMATCH, "current password mismatch");
        }
        if (command.currentPassword().equals(command.newPassword())) {
            throw new BusinessException(AuthErrorCode.PASSWORD_UNCHANGED, "new password equals current");
        }
        accountRecoveryPort.changePassword(session.accountUuid(), command.newPassword());
        passwordChangeSupport.revokeSessions(session.accountUuid(), session.id());
    }
}
