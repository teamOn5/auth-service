package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.AccountRole;

public interface ProfileProvisionPort {

    void open(NewProfile profile);

    /** role: user-service가 구매자(MEMBER)와 판매자(SELLER) 프로필 테이블을 고르는 값. */
    record NewProfile(String accountUuid, AccountRole role, String nickname, String displayName, String contact) {
    }
}
