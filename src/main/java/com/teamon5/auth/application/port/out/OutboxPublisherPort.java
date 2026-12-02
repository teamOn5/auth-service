package com.teamon5.auth.application.port.out;

public interface OutboxPublisherPort {

    void publishPending();
}
