package com.teamon5.auth.adaptor.out.relay;

import com.teamon5.auth.application.port.out.AuthEventRelay;
import com.teamon5.auth.domain.model.OutboxMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LoggingAuthEventRelay implements AuthEventRelay {

    private static final Logger log = LoggerFactory.getLogger(LoggingAuthEventRelay.class);

    @Override
    public void relay(OutboxMessage message) {
        log.info("auth outbox relay type={} aggregate={}", message.eventType(), message.aggregateId());
    }
}
