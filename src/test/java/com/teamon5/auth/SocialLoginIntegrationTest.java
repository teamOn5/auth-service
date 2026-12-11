package com.teamon5.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamon5.auth.adaptor.out.persistence.AuthSessionJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.RefreshTokenJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.SignUpEmailVerificationJpaRepository;
import com.teamon5.auth.application.port.out.AccountRegistrationPort.BuyerRegistration;
import com.teamon5.auth.application.port.out.OAuthProviderPort.OAuthUser;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountRole;
import com.teamon5.auth.domain.model.SocialProvider;
import com.teamon5.auth.support.FakeAccountPorts;
import com.teamon5.auth.support.FakeMailSender;
import com.teamon5.auth.support.FakeOAuthProvider;
import com.teamon5.auth.support.FakeProfileProvision;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({AuthIntegrationTest.Doubles.class, SocialLoginIntegrationTest.OAuthDouble.class})
class SocialLoginIntegrationTest {

    private static final String EMAIL = "social@example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FakeAccountPorts accounts;

    @Autowired
    private FakeProfileProvision profiles;

    @Autowired
    private FakeOAuthProvider oauth;

    @Autowired
    private FakeMailSender mail;

    @Autowired
    private SignUpEmailVerificationJpaRepository verifications;

    @Autowired
    private AuthSessionJpaRepository sessions;

    @Autowired
    private RefreshTokenJpaRepository refreshTokens;

    @BeforeEach
    void reset() {
        refreshTokens.deleteAll();
        sessions.deleteAll();
        accounts.reset();
        profiles.reset();
        oauth.reset();
        mail.reset();
        verifications.deleteAll();
        oauth.register(SocialProvider.GOOGLE, "g-code", new OAuthUser("g-1", EMAIL, true, "홍길동"));
    }

    @Test
    void 처음_온_사용자는_연락처_없이_구매자로_가입하고_토큰을_받는다() throws Exception {
        socialLogin("google", "g-code")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.role").value("MEMBER"));

        assertThat(accounts.accountCount()).isEqualTo(1);
        assertThat(profiles.last().displayName()).isEqualTo("홍길동");
        assertThat(profiles.last().nickname()).matches("user[a-z0-9]{6}");
        assertThat(profiles.last().contact()).isNull();
        assertThat(profiles.last().role()).isEqualTo(AccountRole.MEMBER);
        assertThat(sessions.findAll()).hasSize(1);
    }

    @Test
    void 다시_로그인하면_계정을_더_만들지_않는다() throws Exception {
        String first = accountUuid(socialLogin("google", "g-code"));
        String second = accountUuid(socialLogin("google", "g-code"));

        assertThat(second).isEqualTo(first);
        assertThat(accounts.accountCount()).isEqualTo(1);
        assertThat(profiles.calls()).isEqualTo(1);
    }

    @Test
    void 같은_이메일의_계정이_있으면_연동한다() throws Exception {
        String existing = accounts.register(new BuyerRegistration("buyer01", "Secret12!", EMAIL)).accountUuid();
        oauth.register(SocialProvider.KAKAO, "k-code", new OAuthUser("777", "Social@Example.com", true, "길동"));

        assertThat(accountUuid(socialLogin("google", "g-code"))).isEqualTo(existing);
        assertThat(accountUuid(socialLogin("kakao", "k-code"))).isEqualTo(existing);
        assertThat(accounts.accountCount()).isEqualTo(1);
        assertThat(profiles.calls()).isZero();
    }

    @Test
    void 인증되지_않은_이메일로는_연동도_가입도_하지_않는다() throws Exception {
        accounts.register(new BuyerRegistration("buyer01", "Secret12!", EMAIL));
        oauth.register(SocialProvider.KAKAO, "unverified", new OAuthUser("1", EMAIL, false, null));
        oauth.register(SocialProvider.KAKAO, "no-email", new OAuthUser("2", null, false, null));

        for (String code : new String[] {"unverified", "no-email"}) {
            socialLogin("kakao", code)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(AuthErrorCode.SOCIAL_EMAIL_REQUIRED.code()));
        }
        assertThat(accounts.accountCount()).isEqualTo(1);
        assertThat(sessions.findAll()).isEmpty();
    }

    @Test
    void 연동된_계정이_비활성이면_로그인할_수_없다() throws Exception {
        String accountUuid = accountUuid(socialLogin("google", "g-code"));
        accounts.disable(accountUuid);

        socialLogin("google", "g-code")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.ACCOUNT_NOT_ACTIVE.code()));
    }

    @Test
    void 닉네임이_겹치면_다른_닉네임으로_다시_시도한다() throws Exception {
        profiles.rejectNicknames(2);

        socialLogin("google", "g-code").andExpect(status().isOk());

        assertThat(profiles.calls()).isEqualTo(3);
        assertThat(accounts.accountCount()).isEqualTo(1);
    }

    @Test
    void 프로필_생성에_실패하면_계정을_비활성으로_되돌리고_다시_가입할_수_있다() throws Exception {
        profiles.setFail(true);
        socialLogin("google", "g-code")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.PROFILE_SERVICE_UNAVAILABLE.code()));
        assertThat(accounts.emailRegistered(EMAIL)).isFalse();
        assertThat(sessions.findAll()).isEmpty();

        profiles.setFail(false);
        socialLogin("google", "g-code").andExpect(status().isOk());
        assertThat(accounts.emailRegistered(EMAIL)).isTrue();
    }

    @Test
    void 소셜로_가입한_이메일은_일반_가입과_계정_찾기에서_제공자를_알려_준다() throws Exception {
        oauth.register(SocialProvider.KAKAO, "k-code", new OAuthUser("777", "kakao@example.com", true, "길동"));
        socialLogin("google", "g-code").andExpect(status().isOk());
        socialLogin("kakao", "k-code").andExpect(status().isOk());

        for (String path : new String[] {
                "/api/v1/auth/signup/email-code",
                "/api/v1/auth/find-id/email-code",
                "/api/v1/auth/password-reset/email-code"
        }) {
            requestEmailCode(path, EMAIL)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value(AuthErrorCode.EMAIL_SIGNED_UP_WITH_GOOGLE.code()))
                    .andExpect(jsonPath("$.message").value("구글로 가입된 이메일입니다. 구글 로그인을 이용해 주세요."));
            requestEmailCode(path, "kakao@example.com")
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value(AuthErrorCode.EMAIL_SIGNED_UP_WITH_KAKAO.code()));
        }
        assertThat(mail.calls()).isZero();
    }

    @Test
    void 일반_가입_후_연동한_계정은_계정_찾기를_그대로_쓴다() throws Exception {
        accounts.register(new BuyerRegistration("buyer01", "Secret12!", EMAIL));
        socialLogin("google", "g-code").andExpect(status().isOk());

        requestEmailCode("/api/v1/auth/signup/email-code", EMAIL)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.DUPLICATE_EMAIL.code()));
        requestEmailCode("/api/v1/auth/find-id/email-code", EMAIL).andExpect(status().isOk());
        requestEmailCode("/api/v1/auth/password-reset/email-code", EMAIL).andExpect(status().isOk());
    }

    @Test
    void 모르는_제공자_틀린_코드_빈_코드는_거절한다() throws Exception {
        socialLogin("naver", "g-code")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.UNSUPPORTED_PROVIDER.code()));
        socialLogin("google", "wrong")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.SOCIAL_CODE_REJECTED.code()));
        socialLogin("google", "")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4000"));
        assertThat(accounts.accountCount()).isZero();
    }

    private ResultActions requestEmailCode(String path, String email) throws Exception {
        return mockMvc.perform(post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}"));
    }

    private ResultActions socialLogin(String provider, String code) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/oauth/" + provider)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"code\":\"" + code + "\"}"));
    }

    private String accountUuid(ResultActions result) throws Exception {
        String body = result.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).path("data").path("accountUuid").asText();
    }

    @TestConfiguration
    static class OAuthDouble {

        @Bean
        @Primary
        FakeOAuthProvider fakeOAuthProvider() {
            return new FakeOAuthProvider();
        }
    }
}
