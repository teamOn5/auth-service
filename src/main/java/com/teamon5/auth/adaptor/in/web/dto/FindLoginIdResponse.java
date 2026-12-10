package com.teamon5.auth.adaptor.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record FindLoginIdResponse(
        @Schema(description = "앞쪽 절반(최소 2자)만 보이는 로그인 아이디", example = "buy****") String maskedLoginId,
        @Schema(description = "가입 시각(UTC)", example = "2026-12-01T03:00:00Z") Instant joinedAt
) {
}
