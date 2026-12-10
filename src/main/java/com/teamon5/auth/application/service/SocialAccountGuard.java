package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.AccountRecoveryPort;
import com.teamon5.auth.application.port.out.AccountRecoveryPort.RecoverableAccount;
import com.teamon5.auth.application.port.out.SocialAccountPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.SocialProvider;
import org.springframework.stereotype.Component;

/** 소셜 로그인으로 가입한 이메일이면 어느 제공자로 로그인해야 하는지 알려 준다. */
@Component
public class SocialAccountGuard {

    private final AccountRecoveryPort accountRecoveryPort;
    private final SocialAccountPort socialAccountPort;

    public SocialAccountGuard(AccountRecoveryPort accountRecoveryPort, SocialAccountPort socialAccountPort) {
        this.accountRecoveryPort = accountRecoveryPort;
        this.socialAccountPort = socialAccountPort;
    }

    void rejectSocialSignUp(String email) {
        accountRecoveryPort.findActiveByEmail(email)
                .map(RecoverableAccount::accountUuid)
                .ifPresent(this::rejectSocialSignUpAccount);
    }

    void rejectSocialSignUpAccount(String accountUuid) {
        socialAccountPort.findSignUpProvider(accountUuid).ifPresent(provider -> {
            throw new BusinessException(errorCode(provider), "social sign up account");
        });
    }

    private static AuthErrorCode errorCode(SocialProvider provider) {
        return switch (provider) {
            case GOOGLE -> AuthErrorCode.EMAIL_SIGNED_UP_WITH_GOOGLE;
            case KAKAO -> AuthErrorCode.EMAIL_SIGNED_UP_WITH_KAKAO;
        };
    }
}
