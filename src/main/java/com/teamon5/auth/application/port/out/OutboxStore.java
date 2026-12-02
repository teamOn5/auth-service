package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.OutboxMessage;
import java.time.Instant;
import java.util.List;

public interface OutboxStore {

    void save(OutboxMessage message);

    List<OutboxMessage> findUnpublished();

    void markPublished(String eventId, Instant publishedAt);
}
