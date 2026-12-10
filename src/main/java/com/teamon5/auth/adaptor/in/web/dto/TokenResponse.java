package com.teamon5.auth.adaptor.in.web.dto;

import com.teamon5.auth.application.port.in.LoginUseCase;
import io.swagger.v3.oas.annotations.media.Schema;

public record TokenResponse(
        @Schema(description = "계정 uuid. 서비스 API의 X-Account-Id 값") String accountUuid,
        @Schema(description = "API 호출용 토큰. Authorization: Bearer {accessToken}") String accessToken,
        @Schema(description = "재발급용 토큰. 재발급하면 새 값으로 바뀐다") String refreshToken,
        @Schema(description = "accessToken 유효 시간(초)", example = "600") long accessExpiresInSeconds,
        @Schema(description = "refreshToken 유효 시간(초)", example = "172800") long refreshExpiresInSeconds,
        @Schema(description = "계정 종류", allowableValues = {"MEMBER", "SELLER", "MANAGER"}) String role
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
