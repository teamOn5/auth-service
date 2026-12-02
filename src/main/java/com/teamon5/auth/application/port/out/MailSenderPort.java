package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.OtpPurpose;

public interface MailSenderPort {

    void sendOtp(String email, OtpPurpose purpose, String rawCode);
}
