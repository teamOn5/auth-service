package com.teamon5.auth.adaptor.in.web.dto;

public record SignUpResponse(
        String accessToken,
        String refreshToken,
        String role
) {
}
