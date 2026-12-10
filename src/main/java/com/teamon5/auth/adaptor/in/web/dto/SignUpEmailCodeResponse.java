package com.teamon5.auth.adaptor.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record SignUpEmailCodeResponse(
        @Schema(description = "코드 유효 시간(초)", example = "180") long expiresInSeconds,
        @Schema(description = "같은 이메일로 다시 요청하기까지 기다릴 시간(초)", example = "60") long resendAfterSeconds
) {
}
