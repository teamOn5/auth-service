package com.teamon5.auth.adaptor.in.web.dto;

import com.teamon5.auth.domain.model.OtpPurpose;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record IssueOtpRequest(
        @NotBlank String accountUuid,
        @NotBlank @Email String email,
        @NotNull OtpPurpose purpose
) {
}
