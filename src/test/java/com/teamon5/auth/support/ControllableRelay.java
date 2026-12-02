package com.teamon5.auth.support;

import com.teamon5.auth.application.port.out.AuthEventRelay;
import com.teamon5.auth.domain.model.OutboxMessage;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public class ControllableRelay implements AuthEventRelay {

    private final AuthEventRelay delegate;
    private boolean fail;

    public ControllableRelay(AuthEventRelay delegate) {
        this.delegate = delegate;
    }

    public void setFail(boolean fail) {
        this.fail = fail;
    }

    @Override
    public void relay(OutboxMessage message) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new AssertionError("outbox relay called inside a transaction");
        }
        if (fail) {
            throw new IllegalStateException("relay failed");
        }
        if (delegate != null) {
            delegate.relay(message);
        }
    }
}
