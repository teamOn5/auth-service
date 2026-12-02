package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.RefreshToken;
import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenStore {

    void save(RefreshToken refreshToken);

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    void revoke(String refreshTokenId, Instant revokedAt);

    void revokeActiveBySessionId(String sessionId, Instant revokedAt);
}
