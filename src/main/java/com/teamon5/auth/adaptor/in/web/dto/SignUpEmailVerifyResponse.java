package com.teamon5.auth.adaptor.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record SignUpEmailVerifyResponse(
        @Schema(description = "가입 요청의 emailVerificationToken에 넣을 값") String verificationToken,
        @Schema(description = "verificationToken 유효 시간(초)", example = "900") long expiresInSeconds
) {
}
