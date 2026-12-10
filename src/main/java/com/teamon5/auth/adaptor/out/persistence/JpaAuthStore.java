package com.teamon5.auth.adaptor.out.persistence;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.AuthEventStore;
import com.teamon5.auth.application.port.out.OtpChallengeStore;
import com.teamon5.auth.application.port.out.OutboxStore;
import com.teamon5.auth.application.port.out.RefreshTokenStore;
import com.teamon5.auth.application.port.out.SessionStore;
import com.teamon5.auth.domain.exception.AuthErrorCode;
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
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class JpaAuthStore implements SessionStore, RefreshTokenStore, OtpChallengeStore, AuthEventStore, OutboxStore {

    private final AuthSessionJpaRepository sessions;
    private final RefreshTokenJpaRepository refreshTokens;
    private final OtpChallengeJpaRepository otpChallenges;
    private final AuthEventJpaRepository events;
    private final AuthOutboxJpaRepository outbox;

    public JpaAuthStore(
            AuthSessionJpaRepository sessions,
            RefreshTokenJpaRepository refreshTokens,
            OtpChallengeJpaRepository otpChallenges,
            AuthEventJpaRepository events,
            AuthOutboxJpaRepository outbox
    ) {
        this.sessions = sessions;
        this.refreshTokens = refreshTokens;
        this.otpChallenges = otpChallenges;
        this.events = events;
        this.outbox = outbox;
    }

    @Override
    public void save(AuthSession session) {
        sessions.save(toEntity(session));
    }

    @Override
    public Optional<AuthSession> findById(String id) {
        return sessions.findById(id).map(JpaAuthStore::toDomain);
    }

    @Override
    public Optional<AuthSession> findByAccessTokenId(String accessTokenId) {
        return sessions.findByAccessTokenId(accessTokenId).map(JpaAuthStore::toDomain);
    }

    @Override
    public List<AuthSession> findActiveByAccountUuid(String accountUuid) {
        return sessions.findByAccountUuidAndStatus(accountUuid, SessionStatus.ACTIVE).stream()
                .map(JpaAuthStore::toDomain)
                .toList();
    }

    @Override
    @Transactional
    public void updateAccessToken(String sessionId, String accessTokenId, Instant expiresAt) {
        AuthSessionEntity entity = sessions.findById(sessionId)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN, "session missing"));
        entity.replaceAccessToken(accessTokenId, expiresAt);
    }

    @Override
    @Transactional
    public void revokeSession(String sessionId, Instant revokedAt) {
        sessions.findById(sessionId).ifPresent(entity -> entity.revoke(revokedAt));
    }

    @Override
    public void save(RefreshToken refreshToken) {
        refreshTokens.save(toEntity(refreshToken));
    }

    @Override
    public Optional<RefreshToken> findByTokenHash(String tokenHash) {
        return refreshTokens.findByTokenHash(tokenHash).map(JpaAuthStore::toDomain);
    }

    @Override
    @Transactional
    public void revoke(String refreshTokenId, Instant revokedAt) {
        refreshTokens.findById(refreshTokenId).ifPresent(entity -> entity.revoke(revokedAt));
    }

    @Override
    @Transactional
    public void revokeActiveBySessionId(String sessionId, Instant revokedAt) {
        for (RefreshTokenEntity entity : refreshTokens.findBySessionIdAndStatus(sessionId, TokenStatus.ACTIVE)) {
            entity.revoke(revokedAt);
        }
    }

    @Override
    public void save(OtpChallenge challenge) {
        otpChallenges.save(toEntity(challenge));
    }

    @Override
    public Optional<OtpChallenge> findChallenge(String challengeId) {
        return otpChallenges.findById(challengeId).map(JpaAuthStore::toDomain);
    }

    @Override
    public Optional<OtpChallenge> findPending(String accountUuid, String email, OtpPurpose purpose) {
        return otpChallenges.findFirstByAccountUuidAndEmailAndPurposeAndStatusOrderByCreatedAtDesc(
                accountUuid, email, purpose, OtpChallengeStatus.PENDING
        ).map(JpaAuthStore::toDomain);
    }

    @Override
    @Transactional
    public void cancelPending(String accountUuid, OtpPurpose purpose, Instant cancelledAt) {
        for (OtpChallengeEntity entity : otpChallenges.findByAccountUuidAndPurposeAndStatus(
                accountUuid, purpose, OtpChallengeStatus.PENDING)) {
            entity.cancel(cancelledAt);
        }
    }

    @Override
    @Transactional
    public void cancel(String challengeId, Instant cancelledAt) {
        otpChallenges.findById(challengeId).ifPresent(entity -> entity.cancel(cancelledAt));
    }

    @Override
    @Transactional
    public void markVerified(String challengeId, Instant verifiedAt) {
        OtpChallengeEntity entity = otpChallenges.findById(challengeId)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.OTP_NOT_FOUND, "otp missing"));
        entity.markVerified(verifiedAt);
    }

    @Override
    public void save(AuthEvent event) {
        events.save(new AuthEventEntity(
                event.id(), event.accountUuid(), event.type(), event.referenceId(), event.occurredAt()
        ));
    }

    @Override
    public void save(OutboxMessage message) {
        outbox.save(new AuthOutboxEntity(
                message.eventId(), message.eventType(), message.aggregateId(), message.payload(), message.createdAt()
        ));
    }

    @Override
    public List<OutboxMessage> findUnpublished() {
        return outbox.findByPublishedFalseOrderByCreatedAtAsc().stream()
                .map(entity -> new OutboxMessage(
                        entity.getEventId(),
                        entity.getEventType(),
                        entity.getAggregateId(),
                        entity.getPayload(),
                        entity.getCreatedAt()
                ))
                .toList();
    }

    @Override
    @Transactional
    public void markPublished(String eventId, Instant publishedAt) {
        AuthOutboxEntity entity = outbox.findByEventId(eventId)
                .orElseThrow(() -> new IllegalStateException("outbox event missing"));
        entity.markPublished(publishedAt);
    }

    private static AuthSessionEntity toEntity(AuthSession session) {
        return new AuthSessionEntity(
                session.id(),
                session.accountUuid(),
                session.accessTokenId(),
                session.status(),
                session.expiresAt(),
                session.revokedAt(),
                session.createdAt()
        );
    }

    private static AuthSession toDomain(AuthSessionEntity entity) {
        return AuthSession.restore(
                entity.getId(),
                entity.getAccountUuid(),
                entity.getAccessTokenId(),
                entity.getCreatedAt(),
                entity.getExpiresAt(),
                entity.getStatus(),
                entity.getRevokedAt()
        );
    }

    private static RefreshTokenEntity toEntity(RefreshToken token) {
        return new RefreshTokenEntity(
                token.id(),
                token.sessionId(),
                token.accountUuid(),
                token.tokenHash(),
                token.status(),
                token.expiresAt(),
                token.revokedAt(),
                token.createdAt()
        );
    }

    private static RefreshToken toDomain(RefreshTokenEntity entity) {
        return RefreshToken.restore(
                entity.getId(),
                entity.getSessionId(),
                entity.getAccountUuid(),
                entity.getTokenHash(),
                entity.getExpiresAt(),
                entity.getCreatedAt(),
                entity.getStatus(),
                entity.getRevokedAt()
        );
    }

    private static OtpChallengeEntity toEntity(OtpChallenge challenge) {
        return new OtpChallengeEntity(
                challenge.id(),
                challenge.accountUuid(),
                challenge.email(),
                challenge.purpose(),
                challenge.codeHash(),
                challenge.status(),
                challenge.expiresAt(),
                challenge.createdAt(),
                challenge.verifiedAt(),
                challenge.cancelledAt()
        );
    }

    private static OtpChallenge toDomain(OtpChallengeEntity entity) {
        return OtpChallenge.restore(
                entity.getId(),
                entity.getAccountUuid(),
                entity.getEmail(),
                entity.getPurpose(),
                entity.getCodeHash(),
                entity.getExpiresAt(),
                entity.getCreatedAt(),
                entity.getStatus(),
                entity.getVerifiedAt(),
                entity.getCancelledAt()
        );
    }
}
