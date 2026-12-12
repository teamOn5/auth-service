package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.GetMyAccountUseCase;
import com.teamon5.auth.application.port.out.AccountDetailPort;
import com.teamon5.auth.application.port.out.AccountDetailPort.AccountDetail;
import com.teamon5.auth.application.port.out.SocialAccountPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AuthSession;
import org.springframework.stereotype.Service;

@Service
public class GetMyAccountService implements GetMyAccountUseCase {

    private final ActiveSessionFinder activeSessionFinder;
    private final AccountDetailPort accountDetailPort;
    private final SocialAccountPort socialAccountPort;

    public GetMyAccountService(
            ActiveSessionFinder activeSessionFinder,
            AccountDetailPort accountDetailPort,
            SocialAccountPort socialAccountPort
    ) {
        this.activeSessionFinder = activeSessionFinder;
        this.accountDetailPort = accountDetailPort;
        this.socialAccountPort = socialAccountPort;
    }

    @Override
    public MyAccount get(Query query) {
        AuthSession session = activeSessionFinder.find(query.accessToken());
        AccountDetail detail = accountDetailPort.findDetail(session.accountUuid())
                .orElseThrow(() -> new BusinessException(AuthErrorCode.ACCOUNT_NOT_FOUND, "account missing"));
        return new MyAccount(
                detail.loginId(),
                detail.email(),
                detail.createdAt(),
                socialAccountPort.findSignUpProvider(detail.accountUuid()).orElse(null),
                socialAccountPort.findLinkedProviders(detail.accountUuid())
        );
    }
}
