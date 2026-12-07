package com.teamon5.auth.adaptor.out.revocation;

import com.teamon5.auth.application.port.out.AccessTokenRevocationPort;
import com.teamon5.auth.application.service.JwtProperties;
import java.time.Duration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class RedisAccessTokenRevocationAdapter implements AccessTokenRevocationPort {

    // gateway-server RedisRevokedAccessTokenLookup 과 같은 키다. 바꾸면 양쪽을 함께 바꾼다.
    static final String KEY_PREFIX = "auth:revoked:";
    private static final int MAX_ATTEMPTS = 2;

    private final StringRedisTemplate redis;
    private final Duration ttl;

    public RedisAccessTokenRevocationAdapter(StringRedisTemplate redis, JwtProperties jwtProperties) {
        this.redis = redis;
        // access 토큰은 발급 후 accessTtl 이 지나면 JWT exp 로 거절된다. 키도 그만큼만 남긴다.
        this.ttl = jwtProperties.accessTtl();
    }

    @Override
    public void revoke(String accessTokenId) {
        RuntimeException last = null;
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            try {
                redis.opsForValue().set(KEY_PREFIX + accessTokenId, "1", ttl);
                return;
            } catch (RuntimeException exception) {
                last = exception;
            }
        }
        throw last;
    }
}
