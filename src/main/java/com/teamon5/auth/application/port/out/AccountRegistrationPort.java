package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.AccountRole;
import com.teamon5.auth.domain.model.AccountSnapshot;

public interface AccountRegistrationPort {

    AccountSnapshot register(BuyerRegistration registration);

    void disable(String accountUuid);

    /** 사용 중(ACTIVE)인 계정이 이 이메일을 쓰는지. 대소문자는 구분하지 않는다. */
    boolean emailRegistered(String email);

    record BuyerRegistration(String loginId, String rawPassword, String email, AccountRole role) {

        public BuyerRegistration {
            role = role == null ? AccountRole.MEMBER : role;
        }

        public BuyerRegistration(String loginId, String rawPassword, String email) {
            this(loginId, rawPassword, email, AccountRole.MEMBER);
        }
    }
}
