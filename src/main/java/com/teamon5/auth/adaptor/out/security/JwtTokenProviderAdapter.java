package com.teamon5.auth.adaptor.out.security;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.TokenProviderPort;
import com.teamon5.auth.application.service.JwtProperties;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenProviderAdapter implements TokenProviderPort {

    private static final String CLAIM_TYPE = "type";
    private static final String CLAIM_ROLE = "role";
    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";

    private final SecretKey secretKey;
    private final JwtProperties properties;
    private final Clock clock;

    public JwtTokenProviderAdapter(JwtProperties properties, Clock clock) {
        String secret = properties.secret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET 이 없습니다");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET 은 32바이트 이상이어야 합니다");
        }
        this.secretKey = Keys.hmacShaKeyFor(keyBytes);
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public IssuedTokenPair issue(String accountUuid, AccountRole role) {
        AccountRole tokenRole = role == null ? AccountRole.MEMBER : role;
        Instant now = Instant.now(clock);
        String accessId = UUID.randomUUID().toString();
        String refreshId = UUID.randomUUID().toString();
        Instant accessExpiresAt = now.plus(properties.accessTtl());
        Instant refreshExpiresAt = now.plus(properties.refreshTtl());
        String accessToken = compact(accessId, accountUuid, tokenRole, TYPE_ACCESS, now, accessExpiresAt);
        String refreshToken = compact(refreshId, accountUuid, tokenRole, TYPE_REFRESH, now, refreshExpiresAt);
        return new IssuedTokenPair(accessToken, accessId, accessExpiresAt, refreshToken, refreshId, refreshExpiresAt);
    }

    @Override
    public AccessClaims parseAccess(String token) {
        Claims claims = parse(token, TYPE_ACCESS, AuthErrorCode.INVALID_ACCESS_TOKEN);
        return new AccessClaims(claims.getSubject(), claims.getId(), claims.getExpiration().toInstant(), role(claims));
    }

    @Override
    public RefreshClaims parseRefresh(String token) {
        Claims claims = parse(token, TYPE_REFRESH, AuthErrorCode.INVALID_REFRESH_TOKEN);
        return new RefreshClaims(claims.getSubject(), claims.getId(), claims.getExpiration().toInstant(), role(claims));
    }

    private static AccountRole role(Claims claims) {
        return AccountRole.fromStored(claims.get(CLAIM_ROLE, String.class));
    }

    private String compact(
            String tokenId,
            String accountUuid,
            AccountRole role,
            String type,
            Instant issuedAt,
            Instant expiresAt
    ) {
        return Jwts.builder()
                .id(tokenId)
                .subject(accountUuid)
                .claim(CLAIM_TYPE, type)
                .claim(CLAIM_ROLE, role.name())
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(expiresAt))
                .signWith(secretKey)
                .compact();
    }

    private Claims parse(String token, String expectedType, AuthErrorCode invalid) {
        if (token == null || token.isBlank()) {
            throw new BusinessException(invalid, "token blank");
        }
        try {
            Claims claims = Jwts.parser()
                    .clock(() -> Date.from(Instant.now(clock)))
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            if (!expectedType.equals(claims.get(CLAIM_TYPE, String.class))
                    || claims.getSubject() == null
                    || claims.getId() == null
                    || claims.getExpiration() == null) {
                throw new BusinessException(invalid, "token claims missing");
            }
            return claims;
        } catch (ExpiredJwtException exception) {
            throw new BusinessException(AuthErrorCode.TOKEN_EXPIRED, "token expired");
        } catch (BusinessException exception) {
            throw exception;
        } catch (JwtException | IllegalArgumentException exception) {
            throw new BusinessException(invalid, "token rejected");
        }
    }
}
