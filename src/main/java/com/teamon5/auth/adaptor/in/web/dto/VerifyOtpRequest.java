package com.teamon5.auth.adaptor.in.web.dto;

import com.teamon5.auth.domain.model.OtpPurpose;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record VerifyOtpRequest(
        @Schema(description = "OTP 발송 때와 같은 계정 uuid") @NotBlank String accountUuid,
        @Schema(description = "OTP 발송 때와 같은 이메일", example = "buyer@example.com") @NotBlank @Email String email,
        @Schema(description = "OTP 발송 때와 같은 구분. SIGN_UP 회원가입, LOGIN 로그인", example = "LOGIN")
        @NotNull OtpPurpose purpose,
        @Schema(description = "메일로 받은 코드", example = "123456") @NotBlank String code
) {
}
