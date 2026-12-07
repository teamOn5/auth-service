package com.teamon5.auth.application.port.in;

import com.teamon5.auth.domain.model.AccountRole;

public interface LoginUseCase {

    Result login(Command command);

    record Command(String loginId, String rawPassword) {
    }

    record Result(
            String accountUuid,
            String accessToken,
            String refreshToken,
            long accessExpiresInSeconds,
            long refreshExpiresInSeconds,
            AccountRole role
    ) {
    }
}
