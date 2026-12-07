package com.teamon5.auth.adaptor.in.web.dto;

public record SignUpEmailCodeResponse(long expiresInSeconds, long resendAfterSeconds) {
}
