package com.teamon5.auth.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.teamon5.auth.application.port.out.AuthEventRelay;
import com.teamon5.auth.domain.model.AuthEvent;
import com.teamon5.auth.domain.model.OutboxMessage;
import com.teamon5.auth.support.InMemoryAuthDatabase;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OutboxPublishServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-12T00:00:00Z");

    private final InMemoryAuthDatabase database = new InMemoryAuthDatabase();
    private final List<String> relayed = new ArrayList<>();
    private final AuthEventRelay relay = message -> relayed.add(message.eventType());
    private final OutboxPublishService publisher =
            new OutboxPublishService(database, relay, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        database.save(OutboxMessage.from(AuthEvent.loggedIn("account-1", "session-1", NOW)));
        database.save(OutboxMessage.from(AuthEvent.accountWithdrawn("account-1", NOW)));
    }

    @Test
    void 요청_경로_발행은_감사용_이벤트만_보내고_탈퇴_이벤트는_남긴다() {
        publisher.publishPending();

        assertThat(relayed).containsExactly("LOGGED_IN");
        assertThat(database.findUnpublished()).extracting(OutboxMessage::eventType)
                .containsExactly("ACCOUNT_WITHDRAWN");
    }

    @Test
    void 외부_발행은_다른_서비스가_받는_이벤트만_보낸다() {
        publisher.publishExternalPending();

        assertThat(relayed).containsExactly("ACCOUNT_WITHDRAWN");
        assertThat(database.findUnpublished()).extracting(OutboxMessage::eventType)
                .containsExactly("LOGGED_IN");
    }
}
