package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.OutboxPublisherPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.SignUpPolicy;
import java.util.List;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** 비밀번호 재설정과 변경이 함께 쓰는 규칙 검사와 세션 정리. */
@Component
public class PasswordChangeSupport {

    private static final Logger log = LoggerFactory.getLogger(PasswordChangeSupport.class);

    private final AuthWriteService authWriteService;
    private final OutboxPublisherPort outboxPublisherPort;

    public PasswordChangeSupport(AuthWriteService authWriteService, OutboxPublisherPort outboxPublisherPort) {
        this.authWriteService = authWriteService;
        this.outboxPublisherPort = outboxPublisherPort;
    }

    /** 웹 검증을 거치지 않는 호출도 가입과 같은 비밀번호 규칙으로 막는다. 로그에는 어긴 규칙만 남긴다. */
    void validate(String field, String newPassword) {
        List<SignUpPolicy.Violation> violations = SignUpPolicy.checkPassword(field, newPassword);
        if (!violations.isEmpty()) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "password policy: "
                    + violations.stream().map(SignUpPolicy.Violation::message).collect(Collectors.joining(",")));
        }
    }

    /**
     * 비밀번호를 바꾼 뒤 세션을 끊는다. 비밀번호는 이미 바뀌었으므로 이벤트 발행 실패로 요청을 실패시키지 않는다.
     * 발행하지 못한 이벤트는 아웃박스에 남아 다음 발행 때 나간다.
     */
    void revokeSessions(String accountUuid, String keepSessionId) {
        int revoked = authWriteService.revokeSessions(accountUuid, keepSessionId);
        if (revoked == 0) {
            return;
        }
        try {
            outboxPublisherPort.publishPending();
        } catch (RuntimeException exception) {
            log.warn("session revoke outbox relay failed. accountUuid={}", accountUuid, exception);
        }
    }
}
