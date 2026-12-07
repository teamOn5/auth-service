package com.teamon5.auth.application.port.in;

import com.teamon5.auth.domain.model.AccountRole;

public interface SignUpUseCase {

    Result signUp(Command command);

    record Command(
            String loginId,
            String rawPassword,
            String email,
            String nickname,
            String displayName,
            String contact,
            String role,
            String emailVerificationToken
    ) {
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
