package com.teamon5.auth.adaptor.in.web.dto;

import com.teamon5.auth.adaptor.in.web.validation.ValidNewPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record PasswordResetRequest(
        @NotBlank(message = "이메일을 입력해 주세요.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        @Schema(description = "코드를 인증한 이메일", example = "buyer@example.com")
        String email,
        @NotBlank(message = "이메일 인증을 먼저 완료해 주세요.")
        @Schema(description = "코드 확인 응답의 resetToken")
        String resetToken,
        @ValidNewPassword
        @Schema(description = "새 비밀번호. 8자 이상, 72바이트 이하, 공백 없이 영문 대문자·소문자·숫자·특수문자 중 3종류 이상",
                example = "NewSecret12!")
        String newPassword
) {
}
