package com.teamon5.auth;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamon5.auth.adaptor.out.persistence.AuthSessionJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.RefreshTokenJpaRepository;
import com.teamon5.auth.application.port.out.AccountRegistrationPort.BuyerRegistration;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountSnapshot;
import com.teamon5.auth.domain.model.SocialProvider;
import com.teamon5.auth.support.FakeAccessTokenRevocation;
import com.teamon5.auth.support.FakeAccountPorts;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthIntegrationTest.Doubles.class)
class MyAccountIntegrationTest {

    private static final String LOGIN_ID = "buyer01";
    private static final String PASSWORD = "Secret12!";
    private static final String EMAIL = "buyer@example.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FakeAccountPorts accounts;

    @Autowired
    private FakeAccessTokenRevocation revocation;

    @Autowired
    private AuthSessionJpaRepository sessions;

    @Autowired
    private RefreshTokenJpaRepository refreshTokens;

    private AccountSnapshot buyer;

    @BeforeEach
    void reset() {
        refreshTokens.deleteAll();
        sessions.deleteAll();
        accounts.reset();
        revocation.reset();
        buyer = accounts.register(new BuyerRegistration(LOGIN_ID, PASSWORD, EMAIL));
    }

    @Test
    void 일반_가입_계정은_아이디_이메일_가입_시각을_주고_소셜_정보는_비어_있다() throws Exception {
        me(login())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.loginId").value(LOGIN_ID))
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$.data.createdAt").value(FakeAccountPorts.JOINED_AT.toString()))
                .andExpect(jsonPath("$.data.socialProvider").doesNotExist())
                .andExpect(jsonPath("$.data.socialProviders").value(empty()));
    }

    @Test
    void 일반_가입_후_연동한_제공자는_목록에만_들어간다() throws Exception {
        accounts.link(SocialProvider.KAKAO, "kakao-1", buyer.accountUuid(), false);

        me(login())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.socialProvider").doesNotExist())
                .andExpect(jsonPath("$.data.socialProviders").value(contains("KAKAO")));
    }

    @Test
    void 소셜로_가입한_계정은_가입_제공자를_준다() throws Exception {
        accounts.link(SocialProvider.KAKAO, "kakao-1", buyer.accountUuid(), true);
        accounts.link(SocialProvider.GOOGLE, "google-1", buyer.accountUuid(), false);

        me(login())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.socialProvider").value("KAKAO"))
                .andExpect(jsonPath("$.data.socialProviders").value(contains("KAKAO", "GOOGLE")));
    }

    @Test
    void 로그아웃한_토큰으로는_조회할_수_없다() throws Exception {
        String accessToken = login();
        mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk());

        me(accessToken).andExpect(status().isUnauthorized());
    }

    @Test
    void 조회는_로그인이_필요하다() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.INVALID_ACCESS_TOKEN.code()));
    }

    private String login() throws Exception {
        JsonNode body = objectMapper.readTree(mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("loginId", LOGIN_ID, "password", PASSWORD))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return body.path("data").path("accessToken").asText();
    }

    private ResultActions me(String accessToken) throws Exception {
        return mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken));
    }
}
