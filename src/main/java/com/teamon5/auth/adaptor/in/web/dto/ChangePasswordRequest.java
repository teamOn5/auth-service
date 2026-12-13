package com.teamon5.auth.adaptor.in.web.dto;

import com.teamon5.auth.adaptor.in.web.validation.ValidNewPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;

public record ChangePasswordRequest(
        @NotEmpty(message = "현재 비밀번호를 입력해 주세요.")
        @Schema(description = "지금 쓰는 비밀번호", example = "Secret12!")
        String currentPassword,
        @ValidNewPassword
        @Schema(description = "새 비밀번호. 8자 이상, 72바이트 이하, 공백 없이 영문 대문자·소문자·숫자·특수문자 중 3종류 이상",
                example = "NewSecret12!")
        String newPassword
) {
}
