package com.teamon5.auth.adaptor.out.relay;

import com.msa.common.event.EventEnvelope;
import com.msa.common.event.EventJson;
import com.msa.common.event.EventTopics;
import com.msa.common.event.auth.AccountWithdrawnEvent;
import com.teamon5.auth.application.port.out.AuthEventRelay;
import com.teamon5.auth.domain.model.AuthEventType;
import com.teamon5.auth.domain.model.OutboxMessage;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * 다른 서비스가 받는 탈퇴 이벤트만 Kafka 로 보내고, 로그인·OTP 같은 감사용 이벤트는 로그로만 남긴다.
 * 전송이 확인돼야 아웃박스를 발행 완료로 표시하므로 보낸 결과를 기다린다.
 */
@Component
@ConditionalOnProperty(name = "auth.outbox.kafka.enabled", havingValue = "true")
public class KafkaAuthEventRelay implements AuthEventRelay {

    private static final Logger log = LoggerFactory.getLogger(KafkaAuthEventRelay.class);

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Duration sendTimeout;

    public KafkaAuthEventRelay(
            KafkaTemplate<String, String> kafkaTemplate,
            @Value("${auth.outbox.kafka.send-timeout:5s}") Duration sendTimeout
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.sendTimeout = sendTimeout;
    }

    @Override
    public void relay(OutboxMessage message) {
        if (!AuthEventType.ACCOUNT_WITHDRAWN.name().equals(message.eventType())) {
            log.info("auth outbox relay type={} aggregate={}", message.eventType(), message.aggregateId());
            return;
        }
        EventEnvelope<AccountWithdrawnEvent> envelope = withdrawn(message);
        try {
            kafkaTemplate.send(EventTopics.AUTH_EVENTS, envelope.kafkaKey(), EventJson.toJson(envelope))
                    .get(sendTimeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("auth event send interrupted", exception);
        } catch (ExecutionException | TimeoutException exception) {
            throw new IllegalStateException("auth event send failed. eventId=" + message.eventId(), exception);
        }
    }

    // 아웃박스 eventId 를 그대로 써서 다시 보내도 받는 쪽이 같은 이벤트로 거를 수 있게 한다.
    private static EventEnvelope<AccountWithdrawnEvent> withdrawn(OutboxMessage message) {
        AccountWithdrawnEvent payload = new AccountWithdrawnEvent(message.aggregateId(), message.createdAt());
        return new EventEnvelope<>(message.eventId(), payload.eventType(), payload.aggregateType(),
                payload.aggregateUuid(), message.createdAt(), payload);
    }
}
