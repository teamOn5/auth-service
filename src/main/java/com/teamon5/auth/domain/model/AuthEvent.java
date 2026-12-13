package com.teamon5.auth.domain.model;

import java.time.Instant;
import java.util.UUID;

public record AuthEvent(
        String id,
        String accountUuid,
        AuthEventType type,
        String referenceId,
        Instant occurredAt
) {

    public static AuthEvent loggedIn(String accountUuid, String sessionId, Instant occurredAt) {
        return create(accountUuid, AuthEventType.LOGGED_IN, sessionId, occurredAt);
    }

    public static AuthEvent loggedOut(String accountUuid, String sessionId, Instant occurredAt) {
        return create(accountUuid, AuthEventType.LOGGED_OUT, sessionId, occurredAt);
    }

    public static AuthEvent refreshed(String accountUuid, String sessionId, Instant occurredAt) {
        return create(accountUuid, AuthEventType.REFRESHED, sessionId, occurredAt);
    }

    public static AuthEvent sessionRevoked(String accountUuid, String sessionId, Instant occurredAt) {
        return create(accountUuid, AuthEventType.SESSION_REVOKED, sessionId, occurredAt);
    }

    public static AuthEvent otpIssued(String accountUuid, String challengeId, Instant occurredAt) {
        return create(accountUuid, AuthEventType.OTP_ISSUED, challengeId, occurredAt);
    }

    public static AuthEvent otpVerified(String accountUuid, String challengeId, Instant occurredAt) {
        return create(accountUuid, AuthEventType.OTP_VERIFIED, challengeId, occurredAt);
    }

    public static AuthEvent otpCancelled(String accountUuid, String challengeId, Instant occurredAt) {
        return create(accountUuid, AuthEventType.OTP_CANCELLED, challengeId, occurredAt);
    }

    public static AuthEvent accountWithdrawn(String accountUuid, Instant occurredAt) {
        return create(accountUuid, AuthEventType.ACCOUNT_WITHDRAWN, null, occurredAt);
    }

    private static AuthEvent create(String accountUuid, AuthEventType type, String referenceId, Instant occurredAt) {
        return new AuthEvent(UUID.randomUUID().toString(), accountUuid, type, referenceId, occurredAt);
    }
}
