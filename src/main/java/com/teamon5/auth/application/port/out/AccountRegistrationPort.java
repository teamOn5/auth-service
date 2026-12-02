package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.AccountSnapshot;

public interface AccountRegistrationPort {

    AccountSnapshot register(BuyerRegistration registration);

    void disable(String accountUuid);

    record BuyerRegistration(String loginId, String rawPassword, String email) {
    }
}
