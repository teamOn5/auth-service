package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.MailSenderPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.Digests;
import com.teamon5.auth.domain.model.OtpPurpose;
import com.teamon5.auth.domain.model.SignUpEmailVerification;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** 이메일 인증 코드 발송과 확인. 가입·아이디 찾기·비밀번호 재설정이 목적(purpose)별로 따로 쓴다. */
@Component
public class EmailVerificationCodes {

    private static final int OTP_BOUND = 1_000_000;
    private static final int TOKEN_BYTES = 32;

    private final SignUpVerificationWriter writer;
    private final MailSenderPort mailSenderPort;
    private final VerificationProperties properties;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public EmailVerificationCodes(
            SignUpVerificationWriter writer,
            MailSenderPort mailSenderPort,
            VerificationProperties properties,
            Clock clock
    ) {
        this.writer = writer;
        this.mailSenderPort = mailSenderPort;
        this.properties = properties;
        this.clock = clock;
    }

    /** 코드를 저장하고 메일로 보낸다. 발송에 실패하면 저장한 코드를 취소한다. */
    public void send(String email, OtpPurpose purpose) {
        String rawCode = String.format(Locale.ROOT, "%06d", secureRandom.nextInt(OTP_BOUND));
        Instant now = Instant.now(clock);
        SignUpEmailVerification saved = writer.issue(SignUpEmailVerification.pending(
                email, purpose, Digests.sha256(rawCode), now, now.plus(properties.otpTtl())
        ));
        try {
            mailSenderPort.sendOtp(email, purpose, rawCode);
        } catch (RuntimeException exception) {
            writer.cancel(saved.id(), Instant.now(clock));
            if (exception instanceof BusinessException businessException) {
                throw businessException;
            }
            throw new BusinessException(AuthErrorCode.MAIL_SEND_FAILED, "verification mail failed");
        }
    }

    /** 코드를 확인하고, 다음 단계에 쓸 토큰 원문을 돌려준다. 저장소에는 토큰 해시만 남는다. */
    public String verify(String email, OtpPurpose purpose, String code) {
        if (!isSixDigits(code)) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "verification code format");
        }
        String token = newToken();
        writer.verify(email, purpose, Digests.sha256(code), Digests.sha256(token), Instant.now(clock));
        return token;
    }

    static String normalizeEmail(String email) {
        String trimmed = email == null ? "" : email.trim();
        if (trimmed.isEmpty() || trimmed.length() > 254 || trimmed.contains(" ") || !trimmed.contains("@")) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "email format");
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean isSixDigits(String code) {
        return code != null && code.length() == 6 && code.chars().allMatch(Character::isDigit);
    }
}
