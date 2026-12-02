package com.teamon5.auth.adaptor.in.web.security;

import com.msa.common.core.error.BusinessException;
import com.msa.common.core.error.ErrorCode;
import com.teamon5.auth.application.port.out.SessionStore;
import com.teamon5.auth.application.port.out.TokenProviderPort;
import com.teamon5.auth.application.port.out.TokenProviderPort.AccessClaims;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AuthSession;
import com.teamon5.auth.domain.model.SessionStatus;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

public class AccessTokenAuthenticationFilter extends OncePerRequestFilter {

    public static final String AUTH_ERROR = "com.teamon5.auth.authErrorCode";

    private static final String BEARER_PREFIX = "Bearer ";

    private final TokenProviderPort tokenProviderPort;
    private final SessionStore sessionStore;
    private final Clock clock;

    public AccessTokenAuthenticationFilter(
            TokenProviderPort tokenProviderPort,
            SessionStore sessionStore,
            Clock clock
    ) {
        this.tokenProviderPort = tokenProviderPort;
        this.sessionStore = sessionStore;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        if (token.isEmpty()) {
            reject(request, AuthErrorCode.INVALID_ACCESS_TOKEN);
            filterChain.doFilter(request, response);
            return;
        }
        try {
            authenticate(request, token);
        } catch (BusinessException exception) {
            reject(request, authCode(exception.getErrorCode()));
        }
        filterChain.doFilter(request, response);
    }

    private void authenticate(HttpServletRequest request, String token) {
        AccessClaims claims = tokenProviderPort.parseAccess(token);
        AuthSession session = sessionStore.findByAccessTokenId(claims.tokenId()).orElse(null);
        if (session == null || !session.accountUuid().equals(claims.accountUuid())) {
            reject(request, AuthErrorCode.INVALID_ACCESS_TOKEN);
            return;
        }
        if (session.status() == SessionStatus.REVOKED) {
            reject(request, AuthErrorCode.TOKEN_REVOKED);
            return;
        }
        if (!session.activeAt(Instant.now(clock))) {
            reject(request, AuthErrorCode.TOKEN_EXPIRED);
            return;
        }
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                claims.accountUuid(),
                null,
                List.of()
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }

    private static void reject(HttpServletRequest request, AuthErrorCode code) {
        request.setAttribute(AUTH_ERROR, code);
        SecurityContextHolder.clearContext();
    }

    private static AuthErrorCode authCode(ErrorCode code) {
        if (code instanceof AuthErrorCode authErrorCode) {
            return authErrorCode;
        }
        return AuthErrorCode.INVALID_ACCESS_TOKEN;
    }
}
