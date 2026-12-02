package com.teamon5.auth.adaptor.in.web.dto;

import com.teamon5.auth.domain.model.OtpPurpose;

public record VerifyOtpResponse(String accountUuid, OtpPurpose purpose) {
}
