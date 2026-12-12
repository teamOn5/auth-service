package com.teamon5.auth.adaptor.out.relay;

import com.msa.common.event.AggregateType;
import com.msa.common.event.EventPayload;
import java.time.Instant;

/**
 * common-event 에 AccountWithdrawnEvent 가 배포되기 전까지 같은 필드·eventType 으로 먼저 발행한다.
 * 배포 버전으로 올리면 이 record 를 지우고 com.msa.common.event.auth.AccountWithdrawnEvent 를 쓴다.
 */
record AccountWithdrawnEvent(String accountUuid, Instant withdrawnAt) implements EventPayload {

    static final String EVENT_TYPE = "AccountWithdrawn";

    @Override
    public String eventType() {
        return EVENT_TYPE;
    }

    @Override
    public AggregateType aggregateType() {
        return AggregateType.USER;
    }

    @Override
    public String aggregateUuid() {
        return accountUuid;
    }
}
