package com.teamon5.auth.adaptor.in.web.dto;

public record SignUpEmailVerifyResponse(String verificationToken, long expiresInSeconds) {
}
