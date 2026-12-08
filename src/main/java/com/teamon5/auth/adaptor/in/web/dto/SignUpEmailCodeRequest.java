package com.teamon5.auth.adaptor.in.web.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record SignUpEmailCodeRequest(@NotBlank @Email String email) {
}
