package com.teamon5.auth.application.port.in;

import com.teamon5.auth.domain.model.OtpPurpose;

public interface IssueOtpUseCase {

    void issue(Command command);

    record Command(String accountUuid, String email, OtpPurpose purpose) {
    }
}
