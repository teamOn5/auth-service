package com.teamon5.auth.application.service;

import com.teamon5.auth.application.port.out.AuthEventRelay;
import com.teamon5.auth.application.port.out.OutboxPublisherPort;
import com.teamon5.auth.application.port.out.OutboxStore;
import com.teamon5.auth.domain.model.AuthEventType;
import com.teamon5.auth.domain.model.OutboxMessage;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;

@Service
public class OutboxPublishService implements OutboxPublisherPort {

    private final OutboxStore outboxStore;
    private final AuthEventRelay authEventRelay;
    private final Clock clock;

    public OutboxPublishService(OutboxStore outboxStore, AuthEventRelay authEventRelay, Clock clock) {
        this.outboxStore = outboxStore;
        this.authEventRelay = authEventRelay;
        this.clock = clock;
    }

    @Override
    public void publishPending() {
        publish(false);
    }

    @Override
    public void publishExternalPending() {
        publish(true);
    }

    private void publish(boolean external) {
        for (OutboxMessage message : outboxStore.findUnpublished()) {
            if (AuthEventType.isExternal(message.eventType()) != external) {
                continue;
            }
            authEventRelay.relay(message);
            outboxStore.markPublished(message.eventId(), Instant.now(clock));
        }
    }
}
