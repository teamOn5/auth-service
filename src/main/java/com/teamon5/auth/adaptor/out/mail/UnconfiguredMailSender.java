package com.teamon5.auth.adaptor.out.mail;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.MailSenderPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.OtpPurpose;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnMissingBean(MailSenderPort.class)
public class UnconfiguredMailSender implements MailSenderPort {

    @Override
    public void sendOtp(String email, OtpPurpose purpose, String rawCode) {
        throw new BusinessException(AuthErrorCode.MAIL_SEND_FAILED, "mail host is blank");
    }
}
