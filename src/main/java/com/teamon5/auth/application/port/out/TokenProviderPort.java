package com.teamon5.auth.application.port.out;

import java.time.Instant;

public interface TokenProviderPort {

    IssuedTokenPair issue(String accountUuid);

    AccessClaims parseAccess(String token);

    RefreshClaims parseRefresh(String token);

    record IssuedTokenPair(
            String accessToken,
            String accessTokenId,
            Instant accessExpiresAt,
            String refreshToken,
            String refreshTokenId,
            Instant refreshExpiresAt
    ) {
    }

    record AccessClaims(String accountUuid, String tokenId, Instant expiresAt) {
    }

    record RefreshClaims(String accountUuid, String tokenId, Instant expiresAt) {
    }
}
