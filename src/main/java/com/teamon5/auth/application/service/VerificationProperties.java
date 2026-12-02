package com.teamon5.auth.application.service;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "auth.verification")
public record VerificationProperties(Duration otpTtl) {
}
