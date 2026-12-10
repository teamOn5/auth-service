package com.teamon5.auth.adaptor.out.mail;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.MailSenderPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.OtpPurpose;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "spring.mail", name = "host")
public class SmtpMailSenderAdapter implements MailSenderPort {

    private static final Logger log = LoggerFactory.getLogger(SmtpMailSenderAdapter.class);

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public SmtpMailSenderAdapter(
            JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String fromAddress
    ) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    @Override
    public void sendOtp(String email, OtpPurpose purpose, String rawCode) {
        SimpleMailMessage message = new SimpleMailMessage();
        if (fromAddress != null && !fromAddress.isBlank()) {
            message.setFrom(fromAddress);
        }
        message.setTo(email);
        message.setSubject(subject(purpose));
        message.setText(body(purpose, rawCode));
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            log.warn("OTP mail failed purpose={}", purpose);
            throw new BusinessException(AuthErrorCode.MAIL_SEND_FAILED, "smtp send failed");
        }
    }

    private static String subject(OtpPurpose purpose) {
        return switch (purpose) {
            case SIGN_UP -> "회원가입 인증 코드";
            case LOGIN -> "로그인 인증 코드";
            case FIND_ID -> "아이디 찾기 인증 코드";
            case RESET_PASSWORD -> "비밀번호 재설정 인증 코드";
        };
    }

    private static String body(OtpPurpose purpose, String rawCode) {
        String action = switch (purpose) {
            case SIGN_UP -> "회원가입";
            case LOGIN -> "로그인";
            case FIND_ID -> "아이디 찾기";
            case RESET_PASSWORD -> "비밀번호 재설정";
        };
        return action + " 인증 코드: " + rawCode;
    }
}
