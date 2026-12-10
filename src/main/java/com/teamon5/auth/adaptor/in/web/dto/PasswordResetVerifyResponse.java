package com.teamon5.auth.adaptor.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record PasswordResetVerifyResponse(
        @Schema(description = "비밀번호 재설정 요청의 resetToken에 넣을 값") String resetToken,
        @Schema(description = "resetToken 유효 시간(초)", example = "900") long expiresInSeconds
) {
}
