package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.OutboxMessage;

public interface AuthEventRelay {

    void relay(OutboxMessage message);
}
