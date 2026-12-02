package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.AccountSnapshot;
import java.util.Optional;

public interface AccountCredentialPort {

    Optional<AccountSnapshot> verify(String loginId, String rawPassword);
}
