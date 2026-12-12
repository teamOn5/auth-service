package com.teamon5.auth.application.port.out;

import java.time.Instant;
import java.util.Optional;

/** 본인 계정 화면에 보여 줄 계정 정보. */
public interface AccountDetailPort {

    Optional<AccountDetail> findDetail(String accountUuid);

    record AccountDetail(String accountUuid, String loginId, String email, Instant createdAt) {
    }
}
