package com.teamon5.auth.support;

import com.teamon5.auth.application.port.out.OutboxStore;
import com.teamon5.auth.domain.model.OutboxMessage;
import java.time.Instant;
import java.util.List;

public class GuardedOutboxStore implements OutboxStore {

    private final OutboxStore delegate;
    private boolean throwOnSave;

    public GuardedOutboxStore(OutboxStore delegate) {
        this.delegate = delegate;
    }

    public void setThrowOnSave(boolean throwOnSave) {
        this.throwOnSave = throwOnSave;
    }

    @Override
    public void save(OutboxMessage message) {
        if (throwOnSave) {
            throw new IllegalStateException("outbox down");
        }
        delegate.save(message);
    }

    @Override
    public List<OutboxMessage> findUnpublished() {
        return delegate.findUnpublished();
    }

    @Override
    public void markPublished(String eventId, Instant publishedAt) {
        delegate.markPublished(eventId, publishedAt);
    }
}
