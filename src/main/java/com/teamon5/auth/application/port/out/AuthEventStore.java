package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.AuthEvent;

public interface AuthEventStore {

    void save(AuthEvent event);
}
