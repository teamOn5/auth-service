package com.teamon5.auth.domain.model;

public enum AuthEventType {
    LOGGED_IN,
    LOGGED_OUT,
    REFRESHED,
    SESSION_REVOKED,
    OTP_ISSUED,
    OTP_VERIFIED,
    OTP_CANCELLED,
    ACCOUNT_WITHDRAWN
}
