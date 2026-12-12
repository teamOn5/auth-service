package com.teamon5.auth.domain.model;

public enum AuthEventType {
    LOGGED_IN,
    LOGGED_OUT,
    REFRESHED,
    SESSION_REVOKED,
    OTP_ISSUED,
    OTP_VERIFIED,
    OTP_CANCELLED,
    ACCOUNT_WITHDRAWN;

    /** 다른 서비스가 받는 이벤트인지. 나머지는 인증 서비스 안의 감사 기록이다. */
    public static boolean isExternal(String eventType) {
        return ACCOUNT_WITHDRAWN.name().equals(eventType);
    }
}
