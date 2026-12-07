package com.teamon5.auth.adaptor.in.web.dto;

import com.teamon5.auth.application.port.in.LoginUseCase;

public record TokenResponse(
        String accountUuid,
        String accessToken,
        String refreshToken,
        long accessExpiresInSeconds,
        long refreshExpiresInSeconds,
        String role
) {
    public static TokenResponse from(LoginUseCase.Result result) {
        return new TokenResponse(
                result.accountUuid(),
                result.accessToken(),
                result.refreshToken(),
                result.accessExpiresInSeconds(),
                result.refreshExpiresInSeconds(),
                result.role().name()
        );
    }
}
