package com.teamon5.auth.application.service;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param otpTtl                  인증 코드 유효 시간
 * @param signupTokenTtl          코드 확인 뒤 가입에 쓸 토큰 유효 시간
 * @param resendCooldown          같은 이메일로 코드를 다시 보내기까지 기다릴 시간
 * @param maxAttempts             코드 하나에 허용하는 오답 횟수
 */
@ConfigurationProperties(prefix = "auth.verification")
public record VerificationProperties(
        Duration otpTtl,
        Duration signupTokenTtl,
        Duration resendCooldown,
        Integer maxAttempts
) {

    public VerificationProperties {
        otpTtl = otpTtl == null ? Duration.ofMinutes(3) : otpTtl;
        signupTokenTtl = signupTokenTtl == null ? Duration.ofMinutes(15) : signupTokenTtl;
        resendCooldown = resendCooldown == null ? Duration.ofSeconds(60) : resendCooldown;
        maxAttempts = maxAttempts == null || maxAttempts < 1 ? 5 : maxAttempts;
    }
}
