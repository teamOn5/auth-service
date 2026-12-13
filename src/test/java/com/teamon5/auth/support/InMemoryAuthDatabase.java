package com.teamon5.auth.support;

import com.teamon5.auth.application.port.out.AuthEventStore;
import com.teamon5.auth.application.port.out.OtpChallengeStore;
import com.teamon5.auth.application.port.out.OutboxStore;
import com.teamon5.auth.application.port.out.RefreshTokenStore;
import com.teamon5.auth.application.port.out.SessionStore;
import com.teamon5.auth.domain.model.AuthEvent;
import com.teamon5.auth.domain.model.AuthSession;
import com.teamon5.auth.domain.model.OtpChallenge;
import com.teamon5.auth.domain.model.OtpChallengeStatus;
import com.teamon5.auth.domain.model.OtpPurpose;
import com.teamon5.auth.domain.model.OutboxMessage;
import com.teamon5.auth.domain.model.RefreshToken;
import com.teamon5.auth.domain.model.SessionStatus;
import com.teamon5.auth.domain.model.TokenStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

public class InMemoryAuthDatabase implements SessionStore, RefreshTokenStore, OtpChallengeStore, AuthEventStore, OutboxStore {

    private final LinkedHashMap<String, AuthSession> sessions = new LinkedHashMap<>();
    private final LinkedHashMap<String, RefreshToken> refreshTokens = new LinkedHashMap<>();
    private final LinkedHashMap<String, OtpChallenge> challenges = new LinkedHashMap<>();
    private final List<AuthEvent> events = new ArrayList<>();
    private final LinkedHashMap<String, StoredOutbox> outbox = new LinkedHashMap<>();

    public List<AuthSession> sessions() {
        return List.copyOf(sessions.values());
    }

    public List<RefreshToken> refreshTokens() {
        return List.copyOf(refreshTokens.values());
    }

    public List<OtpChallenge> challenges() {
        return List.copyOf(challenges.values());
    }

    public List<AuthEvent> events() {
        return List.copyOf(events);
    }

    public List<OutboxMessage> outboxMessages() {
        return outbox.values().stream().map(stored -> stored.message).toList();
    }

    @Override
    public void save(AuthSession session) {
        sessions.put(session.id(), session);
    }

    @Override
    public Optional<AuthSession> findById(String id) {
        return Optional.ofNullable(sessions.get(id));
    }

    @Override
    public Optional<AuthSession> findByAccessTokenId(String accessTokenId) {
        return sessions.values().stream()
                .filter(session -> session.accessTokenId().equals(accessTokenId))
                .findFirst();
    }

    @Override
    public List<AuthSession> findActiveByAccountUuid(String accountUuid) {
        return sessions.values().stream()
                .filter(session -> session.accountUuid().equals(accountUuid))
                .filter(session -> session.status() == SessionStatus.ACTIVE)
                .toList();
    }

    @Override
    public void updateAccessToken(String sessionId, String accessTokenId, Instant expiresAt) {
        AuthSession session = sessions.get(sessionId);
        if (session != null) {
            session.replaceAccessToken(accessTokenId, expiresAt);
        }
    }

    @Override
    public void revokeSession(String sessionId, Instant revokedAt) {
        AuthSession session = sessions.get(sessionId);
        if (session != null) {
            session.revoke(revokedAt);
        }
    }

    @Override
    public void save(RefreshToken refreshToken) {
        refreshTokens.put(refreshToken.id(), refreshToken);
    }

    @Override
    public Optional<RefreshToken> findByTokenHash(String tokenHash) {
        return refreshTokens.values().stream()
                .filter(token -> token.tokenHash().equals(tokenHash))
                .findFirst();
    }

    @Override
    public void revoke(String refreshTokenId, Instant revokedAt) {
        RefreshToken token = refreshTokens.get(refreshTokenId);
        if (token != null) {
            token.revoke(revokedAt);
        }
    }

    @Override
    public void revokeActiveBySessionId(String sessionId, Instant revokedAt) {
        refreshTokens.values().stream()
                .filter(token -> token.sessionId().equals(sessionId) && token.status() == TokenStatus.ACTIVE)
                .forEach(token -> token.revoke(revokedAt));
    }

    @Override
    public void save(OtpChallenge challenge) {
        challenges.put(challenge.id(), challenge);
    }

    @Override
    public Optional<OtpChallenge> findChallenge(String challengeId) {
        return Optional.ofNullable(challenges.get(challengeId));
    }

    @Override
    public Optional<OtpChallenge> findPending(String accountUuid, String email, OtpPurpose purpose) {
        return challenges.values().stream()
                .filter(challenge -> challenge.accountUuid().equals(accountUuid)
                        && challenge.email().equals(email)
                        && challenge.purpose() == purpose
                        && challenge.status() == OtpChallengeStatus.PENDING)
                .reduce((first, second) -> second);
    }

    @Override
    public void cancelPending(String accountUuid, OtpPurpose purpose, Instant cancelledAt) {
        challenges.values().stream()
                .filter(challenge -> challenge.accountUuid().equals(accountUuid)
                        && challenge.purpose() == purpose
                        && challenge.status() == OtpChallengeStatus.PENDING)
                .forEach(challenge -> challenge.cancel(cancelledAt));
    }

    @Override
    public void cancel(String challengeId, Instant cancelledAt) {
        OtpChallenge challenge = challenges.get(challengeId);
        if (challenge != null) {
            challenge.cancel(cancelledAt);
        }
    }

    @Override
    public void markVerified(String challengeId, Instant verifiedAt) {
        OtpChallenge challenge = challenges.get(challengeId);
        if (challenge != null) {
            challenge.markVerified(verifiedAt);
        }
    }

    @Override
    public void save(AuthEvent event) {
        events.add(event);
    }

    @Override
    public void save(OutboxMessage message) {
        outbox.put(message.eventId(), new StoredOutbox(message));
    }

    @Override
    public List<OutboxMessage> findUnpublished() {
        return outbox.values().stream()
                .filter(stored -> !stored.published)
                .map(stored -> stored.message)
                .toList();
    }

    @Override
    public void markPublished(String eventId, Instant publishedAt) {
        StoredOutbox stored = outbox.get(eventId);
        if (stored == null) {
            throw new IllegalStateException("outbox event missing");
        }
        stored.published = true;
        stored.publishedAt = publishedAt;
    }

    private static final class StoredOutbox {
        private final OutboxMessage message;
        private boolean published;
        private Instant publishedAt;

        private StoredOutbox(OutboxMessage message) {
            this.message = message;
        }
    }
}
