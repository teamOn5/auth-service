package com.teamon5.auth.adaptor.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record SignUpRequest(
        @NotBlank String loginId,
        @NotBlank String password,
        @NotBlank String email,
        @NotBlank String nickname,
        @NotBlank String displayName,
        @NotBlank String contact,
        @Schema(description = "계정 종류. MEMBER(기본) 또는 SELLER. MANAGER 는 가입으로 만들 수 없다.",
                allowableValues = {"MEMBER", "SELLER"}, example = "MEMBER")
        String role,
        @Schema(description = "POST /api/v1/auth/signup/email-code/verify 가 준 이메일 인증 토큰. email 과 같은 주소로 받은 것이어야 한다.")
        @NotBlank String emailVerificationToken
) {
}
