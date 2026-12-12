package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.SessionStore;
import com.teamon5.auth.application.port.out.TokenProviderPort;
import com.teamon5.auth.application.port.out.TokenProviderPort.AccessClaims;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AuthSession;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Component;

/** 필터가 이미 확인한 토큰이지만, 요청한 세션을 알아야 하는 작업은 저장소에서 다시 찾는다. */
@Component
public class ActiveSessionFinder {

    private final TokenProviderPort tokenProviderPort;
    private final SessionStore sessionStore;
    private final Clock clock;

    public ActiveSessionFinder(TokenProviderPort tokenProviderPort, SessionStore sessionStore, Clock clock) {
        this.tokenProviderPort = tokenProviderPort;
        this.sessionStore = sessionStore;
        this.clock = clock;
    }

    AuthSession find(String accessToken) {
        if (accessToken == null || accessToken.isBlank()) {
            throw new BusinessException(AuthErrorCode.INVALID_ACCESS_TOKEN, "access token blank");
        }
        AccessClaims claims = tokenProviderPort.parseAccess(accessToken);
        AuthSession session = sessionStore.findByAccessTokenId(claims.tokenId())
                .filter(found -> found.accountUuid().equals(claims.accountUuid()))
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_ACCESS_TOKEN, "session missing"));
        if (!session.activeAt(Instant.now(clock))) {
            throw new BusinessException(AuthErrorCode.TOKEN_REVOKED, "session inactive");
        }
        return session;
    }
}
