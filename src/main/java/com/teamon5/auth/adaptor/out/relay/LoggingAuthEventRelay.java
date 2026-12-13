package com.teamon5.auth.adaptor.out.relay;

import com.teamon5.auth.application.port.out.AuthEventRelay;
import com.teamon5.auth.domain.model.OutboxMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Kafka 를 쓰지 않는 환경(로컬·테스트)의 릴레이. 이벤트를 로그로만 남긴다. */
@Component
@ConditionalOnProperty(name = "auth.outbox.kafka.enabled", havingValue = "false", matchIfMissing = true)
public class LoggingAuthEventRelay implements AuthEventRelay {

    private static final Logger log = LoggerFactory.getLogger(LoggingAuthEventRelay.class);

    @Override
    public void relay(OutboxMessage message) {
        log.info("auth outbox relay type={} aggregate={}", message.eventType(), message.aggregateId());
    }
}
