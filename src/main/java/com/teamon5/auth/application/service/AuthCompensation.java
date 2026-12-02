package com.teamon5.auth.application.service;

import com.teamon5.auth.application.port.out.AuthEventStore;
import com.teamon5.auth.application.port.out.OtpChallengeStore;
import com.teamon5.auth.application.port.out.OutboxStore;
import com.teamon5.auth.application.port.out.RefreshTokenStore;
import com.teamon5.auth.application.port.out.SessionStore;
import com.teamon5.auth.domain.model.AuthEvent;
import com.teamon5.auth.domain.model.AuthSession;
import com.teamon5.auth.domain.model.OtpChallenge;
import com.teamon5.auth.domain.model.OtpChallengeStatus;
import com.teamon5.auth.domain.model.OutboxMessage;
import com.teamon5.auth.domain.model.SessionStatus;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthCompensation {

    private final SessionStore sessionStore;
    private final RefreshTokenStore refreshTokenStore;
    private final OtpChallengeStore otpChallengeStore;
    private final AuthEventStore authEventStore;
    private final OutboxStore outboxStore;

    public AuthCompensation(
            SessionStore sessionStore,
            RefreshTokenStore refreshTokenStore,
            OtpChallengeStore otpChallengeStore,
            AuthEventStore authEventStore,
            OutboxStore outboxStore
    ) {
        this.sessionStore = sessionStore;
        this.refreshTokenStore = refreshTokenStore;
        this.otpChallengeStore = otpChallengeStore;
        this.authEventStore = authEventStore;
        this.outboxStore = outboxStore;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeSession(String sessionId, Instant revokedAt) {
        Optional<AuthSession> session = sessionStore.findById(sessionId);
        if (session.isEmpty() || session.get().status() == SessionStatus.REVOKED) {
            return;
        }
        sessionStore.revokeSession(sessionId, revokedAt);
        refreshTokenStore.revokeActiveBySessionId(sessionId, revokedAt);
        AuthEvent event = AuthEvent.sessionRevoked(session.get().accountUuid(), sessionId, revokedAt);
        authEventStore.save(event);
        outboxStore.save(OutboxMessage.from(event));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void cancelOtp(String challengeId, Instant cancelledAt) {
        Optional<OtpChallenge> challenge = otpChallengeStore.findChallenge(challengeId);
        if (challenge.isEmpty() || challenge.get().status() == OtpChallengeStatus.CANCELLED) {
            return;
        }
        otpChallengeStore.cancel(challengeId, cancelledAt);
        AuthEvent event = AuthEvent.otpCancelled(challenge.get().accountUuid(), challengeId, cancelledAt);
        authEventStore.save(event);
        outboxStore.save(OutboxMessage.from(event));
    }
}
