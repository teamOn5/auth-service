package com.teamon5.auth.adaptor.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @Schema(description = "가입한 아이디", example = "buyer01") @NotBlank String loginId,
        @Schema(description = "비밀번호", example = "Secret12!") @NotBlank String password
) {
}
