package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.AuthSession;
import java.time.Instant;
import java.util.Optional;

public interface SessionStore {

    void save(AuthSession session);

    Optional<AuthSession> findById(String id);

    Optional<AuthSession> findByAccessTokenId(String accessTokenId);

    void updateAccessToken(String sessionId, String accessTokenId, Instant expiresAt);

    void revokeSession(String sessionId, Instant revokedAt);
}
