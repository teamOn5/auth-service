package com.teamon5.auth.adaptor.in.scheduler;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.teamon5.auth.application.port.out.OutboxPublisherPort;
import org.junit.jupiter.api.Test;

class OutboxRelaySchedulerTest {

    private final OutboxPublisherPort publisher = mock(OutboxPublisherPort.class);

    @Test
    void 다른_서비스가_받는_이벤트만_다시_보내고_실패해도_다음_주기를_막지_않는다() {
        doThrow(new IllegalStateException("broker down")).when(publisher).publishExternalPending();

        assertThatCode(() -> new OutboxRelayScheduler(publisher).relay()).doesNotThrowAnyException();

        verify(publisher).publishExternalPending();
        verify(publisher, never()).publishPending();
    }
}
