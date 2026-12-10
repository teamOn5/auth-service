package com.teamon5.auth.adaptor.out.oauth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.OAuthProviderPort.OAuthUser;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.SocialProvider;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

class HttpOAuthProviderAdapterTest {

    private static final OAuthProperties PROPERTIES = new OAuthProperties(
            new OAuthProperties.Client("g-id", "g-secret", "http://front/oauth/google"),
            new OAuthProperties.Client("k-id", "", "http://front/oauth/kakao")
    );

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final HttpOAuthProviderAdapter adapter = new HttpOAuthProviderAdapter(PROPERTIES, builder.build());

    @Test
    void 구글은_코드를_토큰으로_바꾸고_사용자를_읽는다() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", "the-code");
        form.add("client_id", "g-id");
        form.add("redirect_uri", "http://front/oauth/google");
        form.add("client_secret", "g-secret");
        server.expect(requestTo(HttpOAuthProviderAdapter.GOOGLE_TOKEN_URI))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formData(form))
                .andRespond(withSuccess("{\"access_token\":\"at\",\"expires_in\":3599}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(HttpOAuthProviderAdapter.GOOGLE_USER_URI))
                .andExpect(header("Authorization", "Bearer at"))
                .andRespond(withSuccess(
                        "{\"sub\":\"123\",\"email\":\"a@example.com\",\"email_verified\":true,\"name\":\"홍길동\"}",
                        MediaType.APPLICATION_JSON));

        OAuthUser user = adapter.fetchUser(SocialProvider.GOOGLE, "the-code");

        assertThat(user).isEqualTo(new OAuthUser("123", "a@example.com", true, "홍길동"));
        server.verify();
    }

    @Test
    void 카카오는_secret_없이도_요청하고_인증된_이메일만_인증으로_본다() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", "the-code");
        form.add("client_id", "k-id");
        form.add("redirect_uri", "http://front/oauth/kakao");
        server.expect(requestTo(HttpOAuthProviderAdapter.KAKAO_TOKEN_URI))
                .andExpect(content().formData(form))
                .andRespond(withSuccess("{\"access_token\":\"at\"}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(HttpOAuthProviderAdapter.KAKAO_USER_URI))
                .andRespond(withSuccess("""
                        {"id": 987654321, "kakao_account": {"email": "a@example.com",
                         "is_email_valid": true, "is_email_verified": false,
                         "profile": {"nickname": "길동"}}}
                        """, MediaType.APPLICATION_JSON));

        OAuthUser user = adapter.fetchUser(SocialProvider.KAKAO, "the-code");

        assertThat(user).isEqualTo(new OAuthUser("987654321", "a@example.com", false, "길동"));
        server.verify();
    }

    @Test
    void 제공자가_코드를_거절하면_인증_실패다() {
        server.expect(requestTo(HttpOAuthProviderAdapter.GOOGLE_TOKEN_URI))
                .andRespond(withBadRequest().body("{\"error\":\"invalid_grant\"}"));

        assertError(SocialProvider.GOOGLE, adapter, AuthErrorCode.SOCIAL_CODE_REJECTED);
    }

    @Test
    void 제공자_서버_오류는_연결_실패다() {
        server.expect(requestTo(HttpOAuthProviderAdapter.KAKAO_TOKEN_URI)).andRespond(withServerError());

        assertError(SocialProvider.KAKAO, adapter, AuthErrorCode.SOCIAL_PROVIDER_UNAVAILABLE);
    }

    @Test
    void 키가_없는_제공자는_호출하지_않는다() {
        HttpOAuthProviderAdapter unconfigured =
                new HttpOAuthProviderAdapter(new OAuthProperties(null, null), builder.build());

        assertError(SocialProvider.GOOGLE, unconfigured, AuthErrorCode.SOCIAL_NOT_CONFIGURED);
        assertError(SocialProvider.KAKAO, unconfigured, AuthErrorCode.SOCIAL_NOT_CONFIGURED);
        server.verify();
    }

    private static void assertError(SocialProvider provider, HttpOAuthProviderAdapter target, AuthErrorCode code) {
        assertThatThrownBy(() -> target.fetchUser(provider, "the-code"))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(code);
    }
}
