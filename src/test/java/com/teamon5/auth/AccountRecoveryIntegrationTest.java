package com.teamon5.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamon5.auth.adaptor.out.persistence.AuthEventJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.AuthOutboxJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.AuthSessionEntity;
import com.teamon5.auth.adaptor.out.persistence.AuthSessionJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.OtpChallengeJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.RefreshTokenJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.SignUpEmailVerificationJpaRepository;
import com.teamon5.auth.application.port.out.AccountRegistrationPort.BuyerRegistration;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.SessionStatus;
import com.teamon5.auth.support.FakeAccessTokenRevocation;
import com.teamon5.auth.support.FakeAccountPorts;
import com.teamon5.auth.support.FakeMailSender;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;
import java.util.stream.Collectors;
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
class AccountRecoveryIntegrationTest {

    private static final String LOGIN_ID = "buyer01";
    private static final String EMAIL = "buyer@example.com";
    private static final String PASSWORD = "Secret12!";
    private static final String NEW_PASSWORD = "NewSecret12!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FakeAccountPorts accounts;

    @Autowired
    private FakeMailSender mail;

    @Autowired
    private FakeAccessTokenRevocation revocation;

    @Autowired
    private AuthSessionJpaRepository sessions;

    @Autowired
    private RefreshTokenJpaRepository refreshTokens;

    @Autowired
    private OtpChallengeJpaRepository challenges;

    @Autowired
    private SignUpEmailVerificationJpaRepository verifications;

    @Autowired
    private AuthEventJpaRepository events;

    @Autowired
    private AuthOutboxJpaRepository outboxRows;

    @BeforeEach
    void reset() {
        refreshTokens.deleteAll();
        sessions.deleteAll();
        challenges.deleteAll();
        verifications.deleteAll();
        events.deleteAll();
        outboxRows.deleteAll();
        accounts.reset();
        mail.reset();
        revocation.reset();
        accounts.register(new BuyerRegistration(LOGIN_ID, PASSWORD, EMAIL));
    }

    @Test
    void 아이디_찾기는_코드를_확인하면_가린_아이디와_가입_시각을_주고_같은_코드는_다시_못_쓴다() throws Exception {
        postJson("/api/v1/auth/find-id/email-code", Map.of("email", "Buyer@Example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expiresInSeconds").value(180))
                .andExpect(jsonPath("$.data.resendAfterSeconds").value(60));
        String code = mail.lastCode();

        postJson("/api/v1/auth/find-id", Map.of("email", EMAIL, "code", code))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.maskedLoginId").value("buy****"))
                .andExpect(jsonPath("$.data.joinedAt").value("2026-12-01T00:00:00Z"))
                .andExpect(jsonPath("$.data.loginId").doesNotExist());

        postJson("/api/v1/auth/find-id", Map.of("email", EMAIL, "code", code))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.OTP_NOT_FOUND.code()));
    }

    @Test
    void 가입되지_않은_이메일이면_404이고_메일을_보내지_않는다() throws Exception {
        postJson("/api/v1/auth/find-id/email-code", Map.of("email", "nobody@example.com"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.ACCOUNT_NOT_FOUND.code()));
        postJson("/api/v1/auth/password-reset/email-code", Map.of("email", "nobody@example.com"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.ACCOUNT_NOT_FOUND.code()));

        assertThat(mail.calls()).isZero();
        assertThat(verifications.findAll()).isEmpty();
    }

    @Test
    void 목적이_다른_코드로는_인증할_수_없다() throws Exception {
        postJson("/api/v1/auth/find-id/email-code", Map.of("email", EMAIL)).andExpect(status().isOk());

        postJson("/api/v1/auth/password-reset/email-code/verify", Map.of("email", EMAIL, "code", mail.lastCode()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.OTP_NOT_FOUND.code()));
        postJson("/api/v1/auth/signup/email-code/verify", Map.of("email", EMAIL, "code", mail.lastCode()))
                .andExpect(status().isNotFound());
    }

    @Test
    void 비밀번호를_재설정하면_모든_세션이_끊기고_새_비밀번호로만_로그인된다() throws Exception {
        String firstAccess = login(PASSWORD);
        String secondAccess = login(PASSWORD);
        String resetToken = resetToken();

        postJson("/api/v1/auth/password-reset",
                Map.of("email", EMAIL, "resetToken", resetToken, "newPassword", NEW_PASSWORD))
                .andExpect(status().isOk());

        assertThat(sessions.findAll()).hasSize(2).allMatch(row -> row.getStatus() == SessionStatus.REVOKED);
        assertThat(revocation.revoked()).containsExactlyInAnyOrderElementsOf(
                sessions.findAll().stream().map(AuthSessionEntity::getAccessTokenId).toList());
        assertThat(firstAccess).isNotEqualTo(secondAccess);
        postJson("/api/v1/auth/login", Map.of("loginId", LOGIN_ID, "password", PASSWORD))
                .andExpect(status().isUnauthorized());
        login(NEW_PASSWORD);

        postJson("/api/v1/auth/password-reset",
                Map.of("email", EMAIL, "resetToken", resetToken, "newPassword", "Another12!"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.EMAIL_NOT_VERIFIED.code()));
    }

    @Test
    void 재설정_토큰은_인증한_이메일에서만_쓸_수_있다() throws Exception {
        accounts.register(new BuyerRegistration("other01", PASSWORD, "other@example.com"));
        String resetToken = resetToken();

        postJson("/api/v1/auth/password-reset",
                Map.of("email", "other@example.com", "resetToken", resetToken, "newPassword", NEW_PASSWORD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.EMAIL_NOT_VERIFIED.code()));
        postJson("/api/v1/auth/login", Map.of("loginId", "other01", "password", PASSWORD))
                .andExpect(status().isOk());
    }

    @Test
    void 새_비밀번호가_규칙을_어기면_항목별_안내를_주고_토큰은_남는다() throws Exception {
        String resetToken = resetToken();

        postJson("/api/v1/auth/password-reset",
                Map.of("email", EMAIL, "resetToken", resetToken, "newPassword", "short"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4000"))
                .andExpect(jsonPath("$.errors[0].field").value("newPassword"))
                .andExpect(jsonPath("$.errors[0].value").doesNotExist());

        postJson("/api/v1/auth/password-reset",
                Map.of("email", EMAIL, "resetToken", resetToken, "newPassword", NEW_PASSWORD))
                .andExpect(status().isOk());
    }

    @Test
    void 같은_재설정_토큰으로_동시에_요청하면_한_번만_바뀐다() throws Exception {
        String resetToken = resetToken();
        int threads = 5;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<Integer>> results = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                String password = "Concurrent" + i + "!";
                Callable<Integer> task = () -> {
                    start.await();
                    return postJson("/api/v1/auth/password-reset",
                            Map.of("email", EMAIL, "resetToken", resetToken, "newPassword", password))
                            .andReturn().getResponse().getStatus();
                };
                results.add(pool.submit(task));
            }
            start.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> result : results) {
                statuses.add(result.get());
            }
            assertThat(statuses.stream().collect(Collectors.groupingBy(Function.identity(), Collectors.counting())))
                    .containsEntry(200, 1L)
                    .containsEntry(400, (long) threads - 1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void 비밀번호를_변경하면_요청한_세션만_남고_다른_세션은_끊긴다() throws Exception {
        String current = login(PASSWORD);
        String other = login(PASSWORD);

        changePassword(current, PASSWORD, NEW_PASSWORD).andExpect(status().isOk());

        Map<String, SessionStatus> statusByJti = sessions.findAll().stream()
                .collect(Collectors.toMap(AuthSessionEntity::getAccessTokenId, AuthSessionEntity::getStatus));
        assertThat(statusByJti.values()).containsExactlyInAnyOrder(SessionStatus.ACTIVE, SessionStatus.REVOKED);
        String revokedJti = statusByJti.entrySet().stream()
                .filter(entry -> entry.getValue() == SessionStatus.REVOKED)
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow();
        assertThat(revocation.revoked()).containsExactly(revokedJti);

        changePassword(other, NEW_PASSWORD, "Another12!")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.TOKEN_REVOKED.code()));
        changePassword(current, NEW_PASSWORD, "Another12!").andExpect(status().isOk());
        login("Another12!");
    }

    @Test
    void 현재_비밀번호가_틀리거나_새_비밀번호가_같으면_바꾸지_않는다() throws Exception {
        String access = login(PASSWORD);

        changePassword(access, "Wrong12!!", NEW_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.CURRENT_PASSWORD_MISMATCH.code()));
        changePassword(access, PASSWORD, PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.PASSWORD_UNCHANGED.code()));

        assertThat(sessions.findAll()).allMatch(row -> row.getStatus() == SessionStatus.ACTIVE);
        login(PASSWORD);
    }

    @Test
    void 비밀번호_변경은_로그인이_필요하다() throws Exception {
        mockMvc.perform(patch("/api/v1/auth/password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", PASSWORD, "newPassword", NEW_PASSWORD))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.INVALID_ACCESS_TOKEN.code()));
    }

    private String login(String password) throws Exception {
        JsonNode body = objectMapper.readTree(postJson("/api/v1/auth/login",
                        Map.of("loginId", LOGIN_ID, "password", password))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return body.path("data").path("accessToken").asText();
    }

    private String resetToken() throws Exception {
        postJson("/api/v1/auth/password-reset/email-code", Map.of("email", EMAIL)).andExpect(status().isOk());
        JsonNode body = objectMapper.readTree(postJson("/api/v1/auth/password-reset/email-code/verify",
                        Map.of("email", EMAIL, "code", mail.lastCode()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expiresInSeconds").value(900))
                .andReturn().getResponse().getContentAsString());
        String token = body.path("data").path("resetToken").asText();
        assertThat(token).isNotBlank();
        return token;
    }

    private ResultActions changePassword(String accessToken, String current, String next) throws Exception {
        return mockMvc.perform(patch("/api/v1/auth/password")
                .header("Authorization", "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("currentPassword", current, "newPassword", next))));
    }

    private ResultActions postJson(String path, Map<String, String> body) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    private String json(Map<String, String> body) throws Exception {
        return objectMapper.writeValueAsString(body);
    }
}
