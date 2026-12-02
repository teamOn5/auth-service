package com.teamon5.auth.application.port.in;

import com.teamon5.auth.domain.model.OtpPurpose;

public interface VerifyOtpUseCase {

    Result verify(Command command);

    record Command(String accountUuid, String email, OtpPurpose purpose, String code) {
    }

    record Result(String accountUuid, OtpPurpose purpose) {
    }
}
