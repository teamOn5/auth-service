package com.teamon5.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import com.teamon5.auth.adaptor.out.persistence.SignUpEmailVerificationJpaRepository;
import com.teamon5.auth.domain.model.SignUpEmailVerificationStatus;
import com.teamon5.auth.domain.model.SignUpPolicy;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import com.teamon5.auth.adaptor.out.relay.LoggingAuthEventRelay;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountRole;
import com.teamon5.auth.domain.model.Digests;
import com.teamon5.auth.domain.model.OtpChallengeStatus;
import com.teamon5.auth.domain.model.SessionStatus;
import com.teamon5.auth.support.ControllableRelay;
import com.teamon5.auth.support.FakeAccessTokenRevocation;
import com.teamon5.auth.support.FakeAccountPorts;
import com.teamon5.auth.support.FakeMailSender;
import com.teamon5.auth.support.FakeProfileProvision;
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
    private FakeProfileProvision profiles;

    @Autowired
    private FakeMailSender mail;

    @Autowired
    private FakeAccessTokenRevocation revocation;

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
    private SignUpEmailVerificationJpaRepository signupVerifications;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Autowired
    private AuthOutboxJpaRepository outboxRows;

    @BeforeEach
    void reset() {
        refreshTokens.deleteAll();
        sessions.deleteAll();
        challenges.deleteAll();
        signupVerifications.deleteAll();
        events.deleteAll();
        outboxRows.deleteAll();
        accounts.reset();
        profiles.reset();
        revocation.reset();
        mail.reset();
        relay.setFail(false);
        outbox.setThrowOnSave(false);
    }

    @Test
    void API_문서를_연다() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").exists());
    }

    @Test
    void 가입하면_구매_가능한_계정과_프로필만_연결되고_세션이_열린다() throws Exception {
        String body = """
                {"loginId":"buyer01","password":"secret-12","email":"buyer@example.com","nickname":"구매자","displayName":"구매 회원","contact":"010-1111-2222","emailVerificationToken":"%s"}
                """.formatted(verifiedToken("buyer@example.com"));
        JsonNode signup = read(mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON2000"))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andExpect(jsonPath("$.data.role").value("MEMBER"))
                .andExpect(jsonPath("$.data.accountUuid").doesNotExist())
                .andExpect(jsonPath("$.data.email").doesNotExist())
                .andExpect(jsonPath("$.data.nickname").doesNotExist())
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andReturn());

        String accountUuid = profiles.last().accountUuid();
        assertThat(accountUuid).isNotBlank();
        assertThat(accounts.statusOf(accountUuid)).isEqualTo("ACTIVE");
        assertThat(profiles.last().accountUuid()).isEqualTo(accountUuid);
        assertThat(profiles.last().nickname()).isEqualTo("구매자");
        assertThat(profiles.last().contact()).isEqualTo("010-1111-2222");
        assertThat(profiles.last().role()).isEqualTo(AccountRole.MEMBER);
        assertThat(outboxRows.findAll()).allSatisfy(row -> {
            assertThat(row.getPayload()).doesNotContain("구매자");
            assertThat(row.getPayload()).doesNotContain("secret-12");
            assertThat(row.getPayload()).doesNotContain("buyer@example.com");
        });
        assertThat(sessions.findAll()).singleElement().extracting(row -> row.getStatus()).isEqualTo(SessionStatus.ACTIVE);

        // 같은 이메일은 토큰을 쓰기 전에 막는다.
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.DUPLICATE_EMAIL.code()));

        String sameLoginId = """
                {"loginId":"buyer01","password":"secret-12","email":"other@example.com","nickname":"구매자2","displayName":"구매 회원","contact":"010-1111-2223","emailVerificationToken":"%s"}
                """.formatted(verifiedToken("other@example.com"));
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sameLoginId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.DUPLICATE_LOGIN_ID.code()))
                .andExpect(jsonPath("$.message").value(AuthErrorCode.DUPLICATE_LOGIN_ID.message()));
    }

    @Test
    void 프로필_생성이_실패하면_계정을_비활성으로_되돌린다() throws Exception {
        profiles.setFail(true);
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginId":"buyer02","password":"secret-12","email":"buyer2@example.com","nickname":"다른회원","displayName":"구매 회원","contact":"010-3333-4444","emailVerificationToken":"%s"}
                                """.formatted(verifiedToken("buyer2@example.com"))))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value(AuthErrorCode.PROFILE_SERVICE_UNAVAILABLE.message()));
        assertThat(accounts.statusByLoginId("buyer02")).isEqualTo("DISABLED");
        // 가입이 실패했으니 인증은 다시 쓸 수 있게 남는다.
        assertThat(signupVerifications.findAll()).singleElement()
                .extracting(row -> row.getStatus()).isEqualTo(SignUpEmailVerificationStatus.VERIFIED);
        assertThat(profiles.last()).isNull();
        assertThat(sessions.findAll()).isEmpty();
    }

    @Test
    void 셀러로_가입하면_역할이_저장되고_응답과_토큰에_담긴다() throws Exception {
        JsonNode signup = read(mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginId":"seller01","password":"secret-12","email":"seller@example.com","nickname":"셀러","displayName":"셀러 회원","contact":"010-5555-6666","role":"seller","emailVerificationToken":"%s"}
                                """.formatted(verifiedToken("seller@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("SELLER"))
                .andReturn());

        assertThat(accounts.roleByLoginId("seller01")).isEqualTo(AccountRole.SELLER);
        assertThat(profiles.last().role()).isEqualTo(AccountRole.SELLER);
        assertThat(jwtPayload(signup.path("data").path("accessToken").asText())).contains("\"role\":\"SELLER\"");

        JsonNode login = read(mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"seller01\",\"password\":\"secret-12\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("SELLER"))
                .andReturn());

        JsonNode refreshed = read(mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + login.path("data").path("refreshToken").asText() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("SELLER"))
                .andReturn());
        assertThat(jwtPayload(refreshed.path("data").path("accessToken").asText())).contains("\"role\":\"SELLER\"");
    }

    @Test
    void 관리자나_모르는_역할로는_가입할_수_없다() throws Exception {
        for (String role : new String[] {"MANAGER", "ADMIN"}) {
            mockMvc.perform(post("/api/v1/auth/signup")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"loginId":"manager01","password":"secret-12","email":"m@example.com","nickname":"관리자","displayName":"관리자","contact":"010-7777-8888","role":"%s","emailVerificationToken":"unused"}
                                    """.formatted(role)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("COMMON4000"))
                    .andExpect(jsonPath("$.errors[0].field").value("role"))
                    .andExpect(jsonPath("$.errors[0].reason").value(SignUpPolicy.ROLE_NOT_ALLOWED));
        }
        assertThat(accounts.roleByLoginId("manager01")).isNull();
        assertThat(sessions.findAll()).isEmpty();
    }

    @Test
    void 이메일_인증_없이는_가입할_수_없다() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginId":"buyer03","password":"secret-12","email":"buyer3@example.com","nickname":"회원3","displayName":"구매 회원","contact":"010-0000-0003","emailVerificationToken":"forged-token"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.EMAIL_NOT_VERIFIED.code()));
        assertThat(accounts.statusByLoginId("buyer03")).isNull();
    }

    @Test
    void 다른_이메일로_받은_인증_토큰으로는_가입할_수_없다() throws Exception {
        String token = verifiedToken("owner@example.com");
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginId":"buyer04","password":"secret-12","email":"victim@example.com","nickname":"회원4","displayName":"구매 회원","contact":"010-0000-0004","emailVerificationToken":"%s"}
                                """.formatted(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.EMAIL_NOT_VERIFIED.code()));
        assertThat(accounts.statusByLoginId("buyer04")).isNull();
    }

    @Test
    void 인증_코드는_쿨다운_뒤에_다시_보내고_오답이_쌓이면_무효가_된다() throws Exception {
        requestCode("retry@example.com").andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expiresInSeconds").value(180))
                .andExpect(jsonPath("$.data.resendAfterSeconds").value(60));
        requestCode("retry@example.com")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.OTP_RESEND_TOO_SOON.code()));
        assertThat(mail.calls()).isEqualTo(1);

        String wrong = mail.lastCode().equals("000000") ? "111111" : "000000";
        for (int i = 0; i < 4; i++) {
            verifyCode("retry@example.com", wrong)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(AuthErrorCode.OTP_INVALID.code()));
        }
        verifyCode("retry@example.com", wrong)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.OTP_ATTEMPTS_EXCEEDED.code()));
        verifyCode("retry@example.com", mail.lastCode())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.OTP_NOT_FOUND.code()));
    }

    @Test
    void 메일_발송이_실패하면_인증을_취소한다() throws Exception {
        mail.setFail(true);
        requestCode("down@example.com")
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.MAIL_SEND_FAILED.code()));
        assertThat(signupVerifications.findAll()).singleElement()
                .extracting(row -> row.getStatus()).isEqualTo(SignUpEmailVerificationStatus.CANCELLED);
    }

    @Test
    void 이미_가입된_이메일로는_인증_코드를_보내지_않는다() throws Exception {
        signUp("dupmail01", "Dup@Example.com");
        int sent = mail.calls();

        requestCode("dup@example.com")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.DUPLICATE_EMAIL.code()))
                .andExpect(jsonPath("$.message").value(AuthErrorCode.DUPLICATE_EMAIL.message()));
        assertThat(mail.calls()).isEqualTo(sent);
    }

    @Test
    void 인증_뒤에_같은_이메일이_먼저_가입되면_가입을_막고_토큰은_남긴다() throws Exception {
        String first = verifiedToken("race@example.com");
        String second = verifiedTokenAfterCooldown("race@example.com");
        signUpWith("race01", "race@example.com", second);

        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signUpBody("race02", "race@example.com", first)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.DUPLICATE_EMAIL.code()));
        assertThat(accounts.statusByLoginId("race02")).isNull();
    }

    @Test
    void 비활성_계정의_이메일로는_다시_가입할_수_있다() throws Exception {
        profiles.setFail(true);
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signUpBody("again01", "again@example.com", verifiedToken("again@example.com"))))
                .andExpect(status().isBadGateway());
        assertThat(accounts.statusByLoginId("again01")).isEqualTo("DISABLED");

        profiles.setFail(false);
        signUpWith("again02", "again@example.com", verifiedTokenAfterCooldown("again@example.com"));
        assertThat(accounts.statusByLoginId("again02")).isEqualTo("ACTIVE");
    }

    private void signUp(String loginId, String email) throws Exception {
        signUpWith(loginId, email, verifiedToken(email));
    }

    private void signUpWith(String loginId, String email, String token) throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signUpBody(loginId, email, token)))
                .andExpect(status().isOk());
    }

    private static String signUpBody(String loginId, String email, String token) {
        return """
                {"loginId":"%s","password":"secret-12","email":"%s","nickname":"%s","displayName":"회원","contact":"010-0000-0000","emailVerificationToken":"%s"}
                """.formatted(loginId, email, loginId, token);
    }

    /** 재발송 쿨다운을 지난 것처럼 앞선 요청 시각을 당긴다. */
    private String verifiedTokenAfterCooldown(String email) throws Exception {
        jdbc.update("UPDATE signup_email_verification SET created_at = DATEADD('MINUTE', -2, created_at) WHERE email = ?",
                email.toLowerCase());
        return verifiedToken(email);
    }

    private String verifiedToken(String email) throws Exception {
        requestCode(email).andExpect(status().isOk());
        JsonNode verified = read(verifyCode(email, mail.lastCode())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expiresInSeconds").value(900))
                .andReturn());
        String token = verified.path("data").path("verificationToken").asText();
        assertThat(token).isNotBlank();
        return token;
    }

    private org.springframework.test.web.servlet.ResultActions requestCode(String email) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/signup/email-code")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\"}"));
    }

    private org.springframework.test.web.servlet.ResultActions verifyCode(String email, String code) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/signup/email-code/verify")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"code\":\"" + code + "\"}"));
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void 가입_입력_오류는_필드별_안내로_한_번에_내려가고_로그에_입력값을_남기지_않는다(CapturedOutput output) throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"loginId":"ab","password":"weakpw","email":"not-mail","nickname":"a","displayName":"","contact":"010","emailVerificationToken":""}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON4000"))
                .andExpect(jsonPath("$.errors[?(@.field=='loginId')].reason").value(SignUpPolicy.LOGIN_ID_FORMAT))
                .andExpect(jsonPath("$.errors[?(@.field=='password')].reason").value(org.hamcrest.Matchers.containsInAnyOrder(
                        SignUpPolicy.PASSWORD_TOO_SHORT, SignUpPolicy.PASSWORD_COMBINATION)))
                .andExpect(jsonPath("$.errors[?(@.field=='password')].value").value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.nullValue())))
                .andExpect(jsonPath("$.errors[?(@.field=='email')].reason").value(SignUpPolicy.EMAIL_FORMAT))
                .andExpect(jsonPath("$.errors[?(@.field=='nickname')].reason").value(SignUpPolicy.NICKNAME_FORMAT))
                .andExpect(jsonPath("$.errors[?(@.field=='displayName')].reason").value(SignUpPolicy.DISPLAY_NAME_REQUIRED))
                .andExpect(jsonPath("$.errors[?(@.field=='emailVerificationToken')].reason").value(SignUpPolicy.VERIFICATION_TOKEN_REQUIRED))
                .andExpect(jsonPath("$.errors.length()").value(7));

        assertThat(output.getOut()).contains("입력 오류 7건", "password=" + SignUpPolicy.PASSWORD_COMBINATION);
        assertThat(output.getOut()).doesNotContain("weakpw");
        assertThat(accounts.statusByLoginId("ab")).isNull();
    }

    @Test
    void 인증_코드_요청_오류도_안내_문구로_내려간다() throws Exception {
        mockMvc.perform(post("/api/v1/auth/signup/email-code/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.com\",\"code\":\"12ab\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("code"))
                .andExpect(jsonPath("$.errors[0].reason").value("인증 코드는 숫자 6자리입니다."));
    }

    @Test
    void 로그인_리프레시_로그아웃이_인증_테이블만_바꾼다() throws Exception {
        JsonNode login = read(mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"user-1\",\"password\":\"secret-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("COMMON2000"))
                .andExpect(jsonPath("$.data.accountUuid").value(FakeAccountPorts.ACCOUNT_ID))
                .andExpect(jsonPath("$.data.role").value("MEMBER"))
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
        assertThat(revocation.revoked()).containsExactly(sessions.findAll().get(0).getAccessTokenId());

        mockMvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + nextAccess))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.TOKEN_REVOKED.code()))
                .andExpect(jsonPath("$.message").value(AuthErrorCode.TOKEN_REVOKED.message()));
    }

    @Test
    void 폐기된_리프레시_재사용은_커밋_뒤_현재_access_jti를_블랙리스트에_남긴다() throws Exception {
        JsonNode login = read(mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"loginId\":\"user-1\",\"password\":\"secret-1\"}"))
                .andExpect(status().isOk())
                .andReturn());
        String refreshToken = login.path("data").path("refreshToken").asText();
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isOk());
        String currentJti = sessions.findAll().get(0).getAccessTokenId();

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(AuthErrorCode.TOKEN_REVOKED.code()));
        assertThat(sessions.findAll()).allMatch(row -> row.getStatus() == SessionStatus.REVOKED);
        assertThat(revocation.revoked()).containsExactly(currentJti);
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

    private static String jwtPayload(String token) {
        String payload = token.substring(token.indexOf('.') + 1, token.lastIndexOf('.'));
        return new String(java.util.Base64.getUrlDecoder().decode(payload), java.nio.charset.StandardCharsets.UTF_8);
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
        FakeProfileProvision fakeProfileProvision() {
            return new FakeProfileProvision();
        }

        @Bean
        @Primary
        FakeAccessTokenRevocation fakeAccessTokenRevocation() {
            return new FakeAccessTokenRevocation();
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
