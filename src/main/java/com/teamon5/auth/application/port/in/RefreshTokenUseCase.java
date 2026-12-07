package com.teamon5.auth.application.port.in;

import com.teamon5.auth.domain.model.AccountRole;

public interface RefreshTokenUseCase {

    Result refresh(Command command);

    record Command(String refreshToken) {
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
