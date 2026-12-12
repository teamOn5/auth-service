package com.teamon5.auth.application.service;

import com.teamon5.auth.application.port.in.WithdrawAccountUseCase;
import com.teamon5.auth.application.port.out.AccountWithdrawalPort;
import com.teamon5.auth.application.port.out.OutboxPublisherPort;
import com.teamon5.auth.domain.model.AuthSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 계정 저장소와 인증 저장소가 달라 한 트랜잭션으로 묶을 수 없다. 계정을 먼저 탈퇴시키고 세션·이벤트를 남긴다.
 * 세션·이벤트 저장이 실패하면 세션이 살아 있으므로 같은 토큰으로 다시 요청할 수 있고, 계정 탈퇴는 다시 해도 같다.
 */
@Service
public class WithdrawAccountService implements WithdrawAccountUseCase {

    private static final Logger log = LoggerFactory.getLogger(WithdrawAccountService.class);

    private final ActiveSessionFinder activeSessionFinder;
    private final AccountWithdrawalPort accountWithdrawalPort;
    private final AuthWriteService authWriteService;
    private final OutboxPublisherPort outboxPublisherPort;

    public WithdrawAccountService(
            ActiveSessionFinder activeSessionFinder,
            AccountWithdrawalPort accountWithdrawalPort,
            AuthWriteService authWriteService,
            OutboxPublisherPort outboxPublisherPort
    ) {
        this.activeSessionFinder = activeSessionFinder;
        this.accountWithdrawalPort = accountWithdrawalPort;
        this.authWriteService = authWriteService;
        this.outboxPublisherPort = outboxPublisherPort;
    }

    @Override
    public void withdraw(Command command) {
        AuthSession session = activeSessionFinder.find(command.accessToken());
        accountWithdrawalPort.withdraw(session.accountUuid());
        authWriteService.withdraw(session.accountUuid());
        // 탈퇴는 이미 끝났으므로 발행 실패로 요청을 실패시키지 않는다. 이벤트는 아웃박스에 남아 다음 발행 때 나간다.
        try {
            outboxPublisherPort.publishPending();
            outboxPublisherPort.publishExternalPending();
        } catch (RuntimeException exception) {
            log.warn("withdraw outbox relay failed. accountUuid={}", session.accountUuid(), exception);
        }
    }
}
