package com.teamon5.auth.adaptor.in.scheduler;

import com.teamon5.auth.application.port.out.OutboxPublisherPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 다른 서비스가 받는 이벤트 중 요청 직후 보내지 못한 것을 다시 보낸다. 요청 쪽 발행과 겹치면 같은 이벤트가 두 번 나갈 수
 * 있어 받는 쪽은 eventId 로 중복을 거른다.
 */
@Component
@ConditionalOnProperty(name = "auth.outbox.relay.enabled", havingValue = "true")
public class OutboxRelayScheduler {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelayScheduler.class);

    private final OutboxPublisherPort outboxPublisherPort;

    public OutboxRelayScheduler(OutboxPublisherPort outboxPublisherPort) {
        this.outboxPublisherPort = outboxPublisherPort;
    }

    @Scheduled(fixedDelayString = "${auth.outbox.relay.fixed-delay:10s}")
    public void relay() {
        try {
            outboxPublisherPort.publishExternalPending();
        } catch (RuntimeException exception) {
            log.warn("auth outbox relay retry failed", exception);
        }
    }
}
