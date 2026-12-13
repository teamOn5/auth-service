package com.teamon5.auth.adaptor.out.relay;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.msa.common.event.AggregateType;
import com.msa.common.event.EventEnvelope;
import com.msa.common.event.EventJson;
import com.msa.common.event.auth.AccountWithdrawnEvent;
import com.teamon5.auth.domain.model.AuthEvent;
import com.teamon5.auth.domain.model.OutboxMessage;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

class KafkaAuthEventRelayTest {

    private static final String ACCOUNT_UUID = "11111111-1111-1111-1111-111111111111";
    private static final Instant NOW = Instant.parse("2026-12-12T00:00:00Z");

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<String, String> kafkaTemplate = mock(KafkaTemplate.class);
    private final KafkaAuthEventRelay relay = new KafkaAuthEventRelay(kafkaTemplate, Duration.ofSeconds(1));

    @Test
    void 탈퇴_이벤트는_아웃박스_eventId_그대로_계정_키로_auth_events_에_보낸다() {
        OutboxMessage message = OutboxMessage.from(AuthEvent.accountWithdrawn(ACCOUNT_UUID, NOW));
        when(kafkaTemplate.send(anyString(), anyString(), anyString()))
                .thenReturn(CompletableFuture.completedFuture(mock(SendResult.class)));

        relay.relay(message);

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(kafkaTemplate).send(eq("auth.events"), eq(ACCOUNT_UUID), json.capture());
        EventEnvelope<AccountWithdrawnEvent> envelope = EventJson.fromJson(json.getValue(), AccountWithdrawnEvent.class);
        assertThat(envelope.eventId()).isEqualTo(message.eventId());
        assertThat(envelope.eventType()).isEqualTo("AccountWithdrawn");
        assertThat(envelope.aggregateType()).isEqualTo(AggregateType.USER);
        assertThat(envelope.payload()).isEqualTo(new AccountWithdrawnEvent(ACCOUNT_UUID, NOW));
    }

    @Test
    void 감사용_이벤트는_Kafka_로_보내지_않는다() {
        relay.relay(OutboxMessage.from(AuthEvent.loggedIn(ACCOUNT_UUID, "session-1", NOW)));

        verifyNoInteractions(kafkaTemplate);
    }

    @Test
    void 전송이_실패하면_예외를_던져_아웃박스에_남긴다() {
        when(kafkaTemplate.send(anyString(), anyString(), any()))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker down")));

        assertThatThrownBy(() -> relay.relay(OutboxMessage.from(AuthEvent.accountWithdrawn(ACCOUNT_UUID, NOW))))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("auth event send failed");
    }
}
