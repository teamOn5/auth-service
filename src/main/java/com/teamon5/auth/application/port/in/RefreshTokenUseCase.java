package com.teamon5.auth.application.port.in;

public interface RefreshTokenUseCase {

    Result refresh(Command command);

    record Command(String refreshToken) {
    }

    record Result(
            String accountUuid,
            String accessToken,
            String refreshToken,
            long accessExpiresInSeconds,
            long refreshExpiresInSeconds
    ) {
    }
}
