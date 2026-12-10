package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.AuthSession;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SessionStore {

    void save(AuthSession session);

    Optional<AuthSession> findById(String id);

    Optional<AuthSession> findByAccessTokenId(String accessTokenId);

    /** 폐기되지 않은(ACTIVE) 세션. 만료 시각은 보지 않는다. */
    List<AuthSession> findActiveByAccountUuid(String accountUuid);

    void updateAccessToken(String sessionId, String accessTokenId, Instant expiresAt);

    void revokeSession(String sessionId, Instant revokedAt);
}
