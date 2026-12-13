package com.teamon5.auth.adaptor.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record AccountEmailCodeRequest(
        @NotBlank(message = "이메일을 입력해 주세요.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        @Schema(description = "가입할 때 쓴 이메일", example = "buyer@example.com")
        String email
) {
}
