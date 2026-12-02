package com.teamon5.auth.application.port.in;

public interface SignUpUseCase {

    Result signUp(Command command);

    record Command(
            String loginId,
            String rawPassword,
            String email,
            String nickname,
            String displayName,
            String contact
    ) {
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
