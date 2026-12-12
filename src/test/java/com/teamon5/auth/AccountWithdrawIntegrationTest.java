package com.teamon5.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamon5.auth.adaptor.out.persistence.AuthEventEntity;
import com.teamon5.auth.adaptor.out.persistence.AuthEventJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.AuthOutboxJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.AuthSessionEntity;
import com.teamon5.auth.adaptor.out.persistence.AuthSessionJpaRepository;
import com.teamon5.auth.adaptor.out.persistence.RefreshTokenJpaRepository;
import com.teamon5.auth.application.port.out.AccountRegistrationPort.BuyerRegistration;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountSnapshot;
import com.teamon5.auth.domain.model.AuthEventType;
import com.teamon5.auth.domain.model.SessionStatus;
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
class AccountWithdrawIntegrationTest {

    private static final String LOGIN_ID = "buyer01";
    private static final String PASSWORD = "Secret12!";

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

    @Autowired
    private AuthEventJpaRepository events;

    @Autowired
    private AuthOutboxJpaRepository outboxRows;

    private AccountSnapshot buyer;

    @BeforeEach
    void reset() {
        refreshTokens.deleteAll();
        sessions.deleteAll();
        events.deleteAll();
        outboxRows.deleteAll();
        accounts.reset();
        revocation.reset();
        buyer = accounts.register(new BuyerRegistration(LOGIN_ID, PASSWORD, "buyer@example.com"));
    }

    @Test
    void 탈퇴하면_모든_기기의_세션과_토큰을_끊고_탈퇴_이벤트를_남긴다() throws Exception {
        String accessToken = login();
        login();

        withdraw(accessToken).andExpect(status().isOk());

        assertThat(accounts.statusOf(buyer.accountUuid())).isEqualTo("WITHDRAWN");
        assertThat(sessions.findAll()).hasSize(2).allMatch(row -> row.getStatus() == SessionStatus.REVOKED);
        assertThat(revocation.revoked()).containsExactlyInAnyOrderElementsOf(
                sessions.findAll().stream().map(AuthSessionEntity::getAccessTokenId).toList());
        assertThat(events.findAll()).filteredOn(event -> event.getEventType() == AuthEventType.ACCOUNT_WITHDRAWN)
                .singleElement()
                .extracting(AuthEventEntity::getAccountUuid)
                .isEqualTo(buyer.accountUuid());
        assertThat(outboxRows.findAll()).filteredOn(row -> "ACCOUNT_WITHDRAWN".equals(row.getEventType()))
                .singleElement()
                .satisfies(row -> assertThat(row.getAggregateId()).isEqualTo(buyer.accountUuid()));
    }

    @Test
    void 탈퇴한_계정은_로그인할_수_없고_같은_토큰으로_다시_탈퇴할_수_없다() throws Exception {
        String accessToken = login();
        withdraw(accessToken).andExpect(status().isOk());

        postJson("/api/v1/auth/login", Map.of("loginId", LOGIN_ID, "password", PASSWORD))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.ACCOUNT_NOT_ACTIVE.code()));
        withdraw(accessToken).andExpect(status().isUnauthorized());
        assertThat(events.findAll()).filteredOn(event -> event.getEventType() == AuthEventType.ACCOUNT_WITHDRAWN)
                .hasSize(1);
    }

    @Test
    void 탈퇴는_로그인이_필요하다() throws Exception {
        mockMvc.perform(delete("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.INVALID_ACCESS_TOKEN.code()));

        assertThat(accounts.statusOf(buyer.accountUuid())).isEqualTo("ACTIVE");
    }

    private String login() throws Exception {
        JsonNode body = objectMapper.readTree(postJson("/api/v1/auth/login",
                        Map.of("loginId", LOGIN_ID, "password", PASSWORD))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
        return body.path("data").path("accessToken").asText();
    }

    private ResultActions withdraw(String accessToken) throws Exception {
        return mockMvc.perform(delete("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken));
    }

    private ResultActions postJson(String path, Map<String, String> body) throws Exception {
        return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)));
    }
}
