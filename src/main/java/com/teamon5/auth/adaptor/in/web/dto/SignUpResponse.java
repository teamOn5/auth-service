package com.teamon5.auth.adaptor.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record SignUpResponse(
        @Schema(description = "API 호출용 토큰. Authorization: Bearer {accessToken}") String accessToken,
        @Schema(description = "재발급용 토큰") String refreshToken,
        @Schema(description = "계정 종류", allowableValues = {"MEMBER", "SELLER"}) String role
) {
}
