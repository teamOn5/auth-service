package com.teamon5.auth.adaptor.in.web.dto;

import jakarta.validation.constraints.NotBlank;

public record SignUpRequest(
        @NotBlank String loginId,
        @NotBlank String password,
        @NotBlank String email,
        @NotBlank String nickname,
        @NotBlank String displayName,
        @NotBlank String contact
) {
}
