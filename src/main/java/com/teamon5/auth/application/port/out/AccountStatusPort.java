package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.AccountSnapshot;
import java.util.Optional;

public interface AccountStatusPort {

    Optional<AccountSnapshot> findByUuid(String accountUuid);
}
