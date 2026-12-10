package com.teamon5.auth.adaptor.out.oauth;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.OAuthProviderPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.SocialProvider;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class HttpOAuthProviderAdapter implements OAuthProviderPort {

    static final String GOOGLE_TOKEN_URI = "https://oauth2.googleapis.com/token";
    static final String GOOGLE_USER_URI = "https://openidconnect.googleapis.com/v1/userinfo";
    static final String KAKAO_TOKEN_URI = "https://kauth.kakao.com/oauth/token";
    static final String KAKAO_USER_URI = "https://kapi.kakao.com/v2/user/me";

    private static final Logger log = LoggerFactory.getLogger(HttpOAuthProviderAdapter.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final OAuthProperties properties;
    private final RestClient restClient;

    @Autowired
    public HttpOAuthProviderAdapter(OAuthProperties properties) {
        this(properties, RestClient.builder().requestFactory(requestFactory()).build());
    }

    HttpOAuthProviderAdapter(OAuthProperties properties, RestClient restClient) {
        this.properties = properties;
        this.restClient = restClient;
    }

    @Override
    public OAuthUser fetchUser(SocialProvider provider, String code) {
        return switch (provider) {
            case GOOGLE -> googleUser(exchange(provider, properties.google(), GOOGLE_TOKEN_URI, code));
            case KAKAO -> kakaoUser(exchange(provider, properties.kakao(), KAKAO_TOKEN_URI, code));
        };
    }

    private String exchange(SocialProvider provider, OAuthProperties.Client client, String tokenUri, String code) {
        // 카카오는 앱 설정에서 client secret 을 끌 수 있다. 구글은 반드시 필요하다.
        if (isBlank(client.clientId()) || isBlank(client.redirectUri())
                || (provider == SocialProvider.GOOGLE && isBlank(client.clientSecret()))) {
            throw new BusinessException(AuthErrorCode.SOCIAL_NOT_CONFIGURED, provider.key() + " keys missing");
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("client_id", client.clientId());
        form.add("redirect_uri", client.redirectUri());
        if (!isBlank(client.clientSecret())) {
            form.add("client_secret", client.clientSecret());
        }
        try {
            TokenBody body = restClient.post()
                    .uri(tokenUri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(TokenBody.class);
            if (body == null || isBlank(body.accessToken())) {
                throw unavailable(provider, "token response empty");
            }
            return body.accessToken();
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().is4xxClientError()) {
                // 응답 본문에는 invalid_grant, redirect_uri 불일치 같은 원인이 담긴다.
                log.warn("{} token exchange rejected: {}", provider.key(), exception.getResponseBodyAsString());
                throw new BusinessException(AuthErrorCode.SOCIAL_CODE_REJECTED, provider.key() + " code rejected");
            }
            throw unavailable(provider, "token status " + exception.getStatusCode().value());
        } catch (RestClientException exception) {
            throw unavailable(provider, "token call failed");
        }
    }

    private OAuthUser googleUser(String accessToken) {
        GoogleUser user = get(SocialProvider.GOOGLE, GOOGLE_USER_URI, accessToken, GoogleUser.class);
        if (isBlank(user.sub())) {
            throw unavailable(SocialProvider.GOOGLE, "user id missing");
        }
        return new OAuthUser(user.sub(), user.email(), Boolean.TRUE.equals(user.emailVerified()), user.name());
    }

    private OAuthUser kakaoUser(String accessToken) {
        KakaoUser user = get(SocialProvider.KAKAO, KAKAO_USER_URI, accessToken, KakaoUser.class);
        if (user.id() == null) {
            throw unavailable(SocialProvider.KAKAO, "user id missing");
        }
        KakaoAccount account = user.account();
        if (account == null) {
            return new OAuthUser(String.valueOf(user.id()), null, false, null);
        }
        boolean verified = Boolean.TRUE.equals(account.emailValid()) && Boolean.TRUE.equals(account.emailVerified());
        String nickname = account.profile() == null ? null : account.profile().nickname();
        return new OAuthUser(String.valueOf(user.id()), account.email(), verified, nickname);
    }

    private <T> T get(SocialProvider provider, String uri, String accessToken, Class<T> type) {
        try {
            T body = restClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(type);
            if (body == null) {
                throw unavailable(provider, "user response empty");
            }
            return body;
        } catch (RestClientException exception) {
            throw unavailable(provider, "user call failed");
        }
    }

    private static BusinessException unavailable(SocialProvider provider, String detail) {
        return new BusinessException(AuthErrorCode.SOCIAL_PROVIDER_UNAVAILABLE, provider.key() + " " + detail);
    }

    private static SimpleClientHttpRequestFactory requestFactory() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(TIMEOUT);
        factory.setReadTimeout(TIMEOUT);
        return factory;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TokenBody(@JsonProperty("access_token") String accessToken) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record GoogleUser(
            String sub,
            String email,
            @JsonProperty("email_verified") Boolean emailVerified,
            String name
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record KakaoUser(Long id, @JsonProperty("kakao_account") KakaoAccount account) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record KakaoAccount(
            String email,
            @JsonProperty("is_email_valid") Boolean emailValid,
            @JsonProperty("is_email_verified") Boolean emailVerified,
            KakaoProfile profile
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record KakaoProfile(String nickname) {
    }
}
