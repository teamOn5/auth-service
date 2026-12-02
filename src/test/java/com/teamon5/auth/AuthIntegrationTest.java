package com.teamon5.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamon5.auth.adaptor.out.persistence.AuthEventJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.AuthOutboxJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.AuthSessionJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.JpaAuthStore;
import com.teamon5.auth.adaptor.out.persistence.OtpChallengeJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.RefreshTokenJpaRepository;
import com.teamon5.auth.adaptor.out.relay.LoggingAuthEventRelay;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.Digests;
import com.teamon5.auth.domain.model.OtpChallengeStatus;
import com.teamon5.auth.domain.model.SessionStatus;
import com.teamon5.auth.support.ControllableRelay;
import com.teamon5.auth.support.FakeAccountPorts;
import com.teamon5.auth.support.FakeMailSender;
import com.teamon5.auth.support.GuardedOutboxStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(AuthIntegrationTest.Doubles.class)
class AuthIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FakeAccountPorts accounts;

    @Autowired
    private FakeMailSender mail;

    @Autowired
    private ControllableRelay relay;

    @Autowired
    private GuardedOutboxStore outbox;

    @Autowired
    private AuthSessionJpaRepository sessions;

    @Autowired
    private RefreshTokenJpaRepository refreshTokens;

    @Autowired
    private OtpChallengeJpaRepository challenges;

    @Autowired
    private AuthEventJpaRepository events;

    @Autowired
    private AuthOutboxJpaRepository outboxRows;

    @BeforeEach
    void reset() {
        refreshTokens.deleteAll();
        sessions.deleteAll();
        challenges.deleteAll();
        events.deleteAll();
        outboxRows.deleteAll();
        accounts.reset();
        mail.reset();
        relay.setFail(false);
        outbox.setThrowOnSave(false);
    }

    @Test
    void 로그인_리프레시_로그아웃이_인증_테이블만_바꾼다() throws Exception {
        JsonNode login = read(mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"user-1\",\"password\":\"secret-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON2000"))
                .andExpect(jsonPath("$.data.accountUuid").value(FakeAccountPorts.ACCOUNT_ID))
                .andReturn());

        String accessToken = login.path("data").path("accessToken").asText();
        String refreshToken = login.path("data").path("refreshToken").asText();
        assertThat(sessions.findAll()).singleElement().extracting(row -> row.getStatus()).isEqualTo(SessionStatus.ACTIVE);
        assertThat(refreshTokens.findAll()).singleElement().satisfies(row -> {
            assertThat(row.getTokenHash()).isEqualTo(Digests.sha256(refreshToken));
            assertThat(row.getTokenHash()).isNotEqualTo("secret-1");
        });
        assertThat(outboxRows.findAll()).allMatch(row -> row.isPublished());
        assertThat(events.findAll()).isNotEmpty();

        JsonNode refreshed = read(mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isOk())
                .andReturn());
        String nextAccess = refreshed.path("data").path("accessToken").asText();
        assertThat(nextAccess).isNotEqualTo(accessToken);

        mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + nextAccess))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("요청이 성공했습니다."));
        assertThat(sessions.findAll()).allMatch(row -> row.getStatus() == SessionStatus.REVOKED);

        mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + nextAccess))
                .andExpect(status().isOk());
    }

    @Test
    void 틀린_비밀번호_응답은_에러_코드_메시지를_쓰고_세션을_남기지_않는다() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"user-1\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.INVALID_CREDENTIALS.code()))
                .andExpect(jsonPath("$.message").value(AuthErrorCode.INVALID_CREDENTIALS.message()))
                .andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 일치하지 않습니다."));
        assertThat(sessions.count()).isZero();
    }

    @Test
    void 아웃박스_저장이_실패하면_세션_행도_남지_않는다() throws Exception {
        outbox.setThrowOnSave(true);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"user-1\",\"password\":\"secret-1\"}"))
                .andExpect(status().isInternalServerError());

        assertThat(sessions.count()).isZero();
        assertThat(refreshTokens.count()).isZero();
    }

    @Test
    void 발행_실패는_발급한_토큰을_폐기한다() throws Exception {
        relay.setFail(true);

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"user-1\",\"password\":\"secret-1\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.AUTH_PUBLISH_FAILED.code()))
                .andExpect(jsonPath("$.message").value(AuthErrorCode.AUTH_PUBLISH_FAILED.message()));

        assertThat(sessions.findAll()).allMatch(row -> row.getStatus() == SessionStatus.REVOKED);
    }

    @Test
    void OTP_발급과_확인이_동작하고_메일_실패는_챌린지를_취소한다() throws Exception {
        String body = """
                {"accountUuid":"%s","email":"user@example.com","purpose":"SIGN_UP"}
                """.formatted(FakeAccountPorts.ACCOUNT_ID);
        mockMvc.perform(post("/api/v1/auth/otp").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
        assertThat(challenges.findAll()).singleElement().satisfies(row -> {
            assertThat(row.getCodeHash()).isEqualTo(Digests.sha256(mail.lastCode()));
            assertThat(row.getStatus()).isEqualTo(OtpChallengeStatus.PENDING);
        });

        String verify = """
                {"accountUuid":"%s","email":"user@example.com","purpose":"SIGN_UP","code":"%s"}
                """.formatted(FakeAccountPorts.ACCOUNT_ID, mail.lastCode());
        mockMvc.perform(post("/api/v1/auth/otp/verify").contentType(MediaType.APPLICATION_JSON).content(verify))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.purpose").value("SIGN_UP"));
        assertThat(challenges.findAll()).singleElement()
                .extracting(row -> row.getStatus())
                .isEqualTo(OtpChallengeStatus.VERIFIED);

        challenges.deleteAll();
        events.deleteAll();
        outboxRows.deleteAll();
        mail.setFail(true);
        mockMvc.perform(post("/api/v1/auth/otp").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value(AuthErrorCode.MAIL_SEND_FAILED.message()));
        assertThat(challenges.findAll()).singleElement()
                .extracting(row -> row.getStatus())
                .isEqualTo(OtpChallengeStatus.CANCELLED);
        assertThat(accounts.status()).isEqualTo("ACTIVE");
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    @TestConfiguration
    static class Doubles {

        @Bean
        @Primary
        FakeAccountPorts fakeAccountPorts() {
            return new FakeAccountPorts();
        }

        @Bean
        @Primary
        FakeMailSender fakeMailSender() {
            return new FakeMailSender();
        }

        @Bean
        @Primary
        ControllableRelay controllableRelay(LoggingAuthEventRelay loggingAuthEventRelay) {
            return new ControllableRelay(loggingAuthEventRelay);
        }

        @Bean
        @Primary
        GuardedOutboxStore guardedOutboxStore(JpaAuthStore jpaAuthStore) {
            return new GuardedOutboxStore(jpaAuthStore);
        }
    }
}
