package com.teamon5.auth.adaptor.in.web.dto;

import com.teamon5.auth.domain.model.OtpPurpose;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record IssueOtpRequest(
        @Schema(description = "계정 uuid (로그인 응답의 accountUuid)") @NotBlank String accountUuid,
        @Schema(description = "계정 이메일", example = "buyer@example.com") @NotBlank @Email String email,
        @Schema(description = "메일 문구 구분. SIGN_UP 회원가입, LOGIN 로그인", example = "LOGIN")
        @NotNull OtpPurpose purpose
) {
}
