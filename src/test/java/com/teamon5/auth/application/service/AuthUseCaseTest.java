package com.teamon5.auth.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.adaptor.out.security.JwtTokenProviderAdapter;
import com.teamon5.auth.application.port.in.IssueOtpUseCase;
import com.teamon5.auth.application.port.in.LoginUseCase;
import com.teamon5.auth.application.port.in.LogoutUseCase;
import com.teamon5.auth.application.port.in.RefreshTokenUseCase;
import com.teamon5.auth.application.port.in.VerifyOtpUseCase;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountRole;
import com.teamon5.auth.domain.model.AuthEventType;
import com.teamon5.auth.domain.model.Digests;
import com.teamon5.auth.domain.model.OtpChallengeStatus;
import com.teamon5.auth.domain.model.OtpPurpose;
import com.teamon5.auth.domain.model.SessionStatus;
import com.teamon5.auth.domain.model.TokenStatus;
import com.teamon5.auth.support.ControllableRelay;
import com.teamon5.auth.support.FakeAccessTokenRevocation;
import com.teamon5.auth.support.FakeAccountPorts;
import com.teamon5.auth.support.FakeMailSender;
import com.teamon5.auth.support.InMemoryAuthDatabase;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AuthUseCaseTest {

    private static final String SECRET = "test-only-jwt-secret-key-at-least-32-bytes-long-2026";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-02T00:00:00Z"));
    private final InMemoryAuthDatabase database = new InMemoryAuthDatabase();
    private final FakeAccountPorts accounts = new FakeAccountPorts();
    private final FakeMailSender mail = new FakeMailSender();
    private final ControllableRelay relay = new ControllableRelay(null);
    private final FakeAccessTokenRevocation revocation = new FakeAccessTokenRevocation();
    private JwtTokenProviderAdapter tokens;
    private LoginService loginService;
    private RefreshTokenService refreshTokenService;
    private LogoutService logoutService;
    private IssueOtpService issueOtpService;
    private VerifyOtpService verifyOtpService;

    @BeforeEach
    void setUp() {
        tokens = new JwtTokenProviderAdapter(
                new JwtProperties(SECRET, Duration.ofMinutes(10), Duration.ofDays(2)),
                clock
        );
        AuthWriteService writes = new AuthWriteService(database, database, database, database, database, tokens, revocation, clock);
        AuthCompensation compensation = new AuthCompensation(database, database, database, database, database);
        OutboxPublishService publisher = new OutboxPublishService(database, relay, clock);
        loginService = new LoginService(accounts, writes, compensation, publisher, clock);
        refreshTokenService = new RefreshTokenService(writes, accounts, tokens, compensation, publisher, clock);
        logoutService = new LogoutService(writes, revocation, publisher);
        issueOtpService = new IssueOtpService(
                accounts, writes, compensation, mail, publisher, new VerificationProperties(Duration.ofMinutes(3), null, null, null), clock
        );
        verifyOtpService = new VerifyOtpService(accounts, writes, compensation, publisher, clock);
    }

    @Test
    void 로그인_성공은_계정_포트로_확인하고_해시와_이벤트만_저장한다() {
        LoginUseCase.Result result = loginService.login(new LoginUseCase.Command("user-1", "secret-1"));

        assertThat(accounts.verifyCalls()).isEqualTo(1);
        assertThat(accounts.lastPassword()).isEqualTo("secret-1");
        assertThat(result.accountUuid()).isEqualTo(FakeAccountPorts.ACCOUNT_ID);
        assertThat(database.sessions()).hasSize(1);
        assertThat(database.sessions().get(0).status()).isEqualTo(SessionStatus.ACTIVE);
        assertThat(database.refreshTokens()).singleElement().satisfies(token -> {
            assertThat(token.tokenHash()).isEqualTo(Digests.sha256(result.refreshToken()));
            assertThat(token.tokenHash()).isNotEqualTo(result.refreshToken());
            assertThat(token.tokenHash()).doesNotContain("secret-1");
        });
        assertThat(database.events()).extracting(event -> event.type()).contains(AuthEventType.LOGGED_IN);
        assertThat(database.outboxMessages()).isNotEmpty();
        assertThat(storedText()).doesNotContain("secret-1");
        assertThat(mail.calls()).isZero();
    }

    @Test
    void 비밀번호가_틀리면_토큰을_만들지_않는다() {
        assertThatThrownBy(() -> loginService.login(new LoginUseCase.Command("user-1", "wrong")))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.INVALID_CREDENTIALS);
        BusinessException exception = catchLogin("user-1", "wrong");
        assertThat(exception.getMessage()).isEqualTo("credential rejected");
        assertThat(exception.getErrorCode().message()).isEqualTo("아이디 또는 비밀번호가 일치하지 않습니다.");
        assertThat(database.sessions()).isEmpty();
    }

    @Test
    void 로그인_불가_상태면_세션을_만들지_않는다() {
        accounts.setStatus("SUSPENDED");

        assertThatThrownBy(() -> loginService.login(new LoginUseCase.Command("user-1", "secret-1")))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.ACCOUNT_NOT_ACTIVE);
        assertThat(database.sessions()).isEmpty();
        assertThat(accounts.status()).isEqualTo("SUSPENDED");
    }

    @Test
    void 발행이_실패하면_발급한_세션과_리프레시를_폐기한다() {
        relay.setFail(true);

        assertThatThrownBy(() -> loginService.login(new LoginUseCase.Command("user-1", "secret-1")))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.AUTH_PUBLISH_FAILED);
        assertThat(database.sessions()).singleElement()
                .extracting(session -> session.status())
                .isEqualTo(SessionStatus.REVOKED);
        assertThat(database.refreshTokens()).allMatch(token -> token.status() == TokenStatus.REVOKED);
    }

    @Test
    void 리프레시는_이전_해시를_폐기하고_새_해시를_저장한다() {
        LoginUseCase.Result login = loginService.login(new LoginUseCase.Command("user-1", "secret-1"));
        String previousHash = Digests.sha256(login.refreshToken());

        RefreshTokenUseCase.Result refreshed = refreshTokenService.refresh(
                new RefreshTokenUseCase.Command(login.refreshToken())
        );

        assertThat(refreshed.accessToken()).isNotEqualTo(login.accessToken());
        assertThat(database.refreshTokens())
                .filteredOn(token -> token.tokenHash().equals(previousHash))
                .singleElement()
                .extracting(token -> token.status())
                .isEqualTo(TokenStatus.REVOKED);
        assertThat(database.refreshTokens())
                .filteredOn(token -> token.tokenHash().equals(Digests.sha256(refreshed.refreshToken())))
                .singleElement()
                .extracting(token -> token.status())
                .isEqualTo(TokenStatus.ACTIVE);
    }

    @Test
    void access_토큰이_만료된_뒤에도_리프레시로_갱신된다() {
        LoginUseCase.Result login = loginService.login(new LoginUseCase.Command("user-1", "secret-1"));
        clock.plus(Duration.ofMinutes(11));

        RefreshTokenUseCase.Result refreshed = refreshTokenService.refresh(
                new RefreshTokenUseCase.Command(login.refreshToken())
        );
        clock.plus(Duration.ofHours(30));
        RefreshTokenUseCase.Result again = refreshTokenService.refresh(
                new RefreshTokenUseCase.Command(refreshed.refreshToken())
        );

        assertThat(again.accessToken()).isNotBlank();
        assertThat(database.sessions()).singleElement()
                .extracting(session -> session.status())
                .isEqualTo(SessionStatus.ACTIVE);
    }

    @Test
    void 리프레시_토큰이_만료되면_갱신하지_않는다() {
        LoginUseCase.Result login = loginService.login(new LoginUseCase.Command("user-1", "secret-1"));
        clock.plus(Duration.ofDays(2).plusMinutes(1));

        assertThatThrownBy(() -> refreshTokenService.refresh(new RefreshTokenUseCase.Command(login.refreshToken())))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.TOKEN_EXPIRED);
    }

    @Test
    void 갱신하면_계정의_현재_역할로_토큰을_만든다() {
        accounts.setRole(AccountRole.MANAGER);
        LoginUseCase.Result login = loginService.login(new LoginUseCase.Command("user-1", "secret-1"));
        assertThat(login.role()).isEqualTo(AccountRole.MANAGER);

        accounts.setRole(AccountRole.MEMBER);
        RefreshTokenUseCase.Result refreshed = refreshTokenService.refresh(
                new RefreshTokenUseCase.Command(login.refreshToken())
        );

        assertThat(refreshed.role()).isEqualTo(AccountRole.MEMBER);
        assertThat(jwtPayload(refreshed.accessToken())).contains("\"role\":\"MEMBER\"");
        assertThat(jwtPayload(refreshed.refreshToken())).contains("\"role\":\"MEMBER\"");
    }

    @Test
    void 정지된_계정은_갱신을_거절하고_세션을_폐기한다() {
        LoginUseCase.Result login = loginService.login(new LoginUseCase.Command("user-1", "secret-1"));
        accounts.setStatus("SUSPENDED");

        assertThatThrownBy(() -> refreshTokenService.refresh(new RefreshTokenUseCase.Command(login.refreshToken())))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.ACCOUNT_NOT_ACTIVE);
        assertThat(database.sessions()).allMatch(session -> session.status() == SessionStatus.REVOKED);
        assertThat(database.refreshTokens()).allMatch(token -> token.status() == TokenStatus.REVOKED);
        assertThat(revocation.revoked()).containsExactly(jti(login.accessToken()));
    }

    @Test
    void 계정이_없으면_갱신을_거절하고_세션을_폐기한다() {
        LoginUseCase.Result login = loginService.login(new LoginUseCase.Command("user-1", "secret-1"));
        accounts.setPresent(false);

        assertThatThrownBy(() -> refreshTokenService.refresh(new RefreshTokenUseCase.Command(login.refreshToken())))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.ACCOUNT_NOT_ACTIVE);
        assertThat(database.sessions()).allMatch(session -> session.status() == SessionStatus.REVOKED);
    }

    private static String jwtPayload(String token) {
        String payload = token.substring(token.indexOf('.') + 1, token.lastIndexOf('.'));
        return new String(java.util.Base64.getUrlDecoder().decode(payload), java.nio.charset.StandardCharsets.UTF_8);
    }

    private String jti(String accessToken) {
        return tokens.parseAccess(accessToken).tokenId();
    }

    @Test
    void 폐기된_리프레시를_다시_쓰면_세션을_폐기한다() {
        LoginUseCase.Result login = loginService.login(new LoginUseCase.Command("user-1", "secret-1"));
        RefreshTokenUseCase.Result refreshed = refreshTokenService.refresh(new RefreshTokenUseCase.Command(login.refreshToken()));
        assertThat(revocation.revoked()).isEmpty();

        assertThatThrownBy(() -> refreshTokenService.refresh(new RefreshTokenUseCase.Command(login.refreshToken())))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.TOKEN_REVOKED);
        assertThat(database.sessions()).allMatch(session -> session.status() == SessionStatus.REVOKED);
        assertThat(database.refreshTokens()).allMatch(token -> token.status() == TokenStatus.REVOKED);
        // 탈취로 보고 지금 쓰이는(갱신으로 받은) access 토큰을 블랙리스트에 남긴다.
        assertThat(revocation.revoked()).containsExactly(jti(refreshed.accessToken()));
    }

    @Test
    void 로그아웃은_세션과_리프레시를_폐기하고_다시_호출해도_유지한다() {
        LoginUseCase.Result login = loginService.login(new LoginUseCase.Command("user-1", "secret-1"));

        logoutService.logout(new LogoutUseCase.Command(login.accessToken()));
        int eventsAfterLogout = database.events().size();
        logoutService.logout(new LogoutUseCase.Command(login.accessToken()));

        assertThat(database.sessions()).allMatch(session -> session.status() == SessionStatus.REVOKED);
        assertThat(database.refreshTokens()).allMatch(token -> token.status() == TokenStatus.REVOKED);
        assertThat(database.events()).hasSize(eventsAfterLogout);
        assertThat(database.events()).extracting(event -> event.type()).contains(AuthEventType.LOGGED_OUT);
        // 다시 호출해도 같은 키를 다시 쓴다. Redis 기록이 빠졌던 경우를 메운다.
        assertThat(revocation.revoked()).containsExactly(jti(login.accessToken()), jti(login.accessToken()));
    }

    @Test
    void 로그아웃_블랙리스트_기록이_실패하면_502로_알리고_세션은_폐기된_채_둔다() {
        LoginUseCase.Result login = loginService.login(new LoginUseCase.Command("user-1", "secret-1"));
        revocation.setFail(true);

        assertThatThrownBy(() -> logoutService.logout(new LogoutUseCase.Command(login.accessToken())))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.TOKEN_REVOCATION_FAILED);
        assertThat(database.sessions()).allMatch(session -> session.status() == SessionStatus.REVOKED);

        revocation.setFail(false);
        logoutService.logout(new LogoutUseCase.Command(login.accessToken()));
        assertThat(revocation.revoked()).containsExactly(jti(login.accessToken()));
    }

    @Test
    void 세션_폐기_경로의_블랙리스트_실패는_원래_에러를_바꾸지_않는다() {
        LoginUseCase.Result login = loginService.login(new LoginUseCase.Command("user-1", "secret-1"));
        accounts.setStatus("SUSPENDED");
        revocation.setFail(true);

        assertThatThrownBy(() -> refreshTokenService.refresh(new RefreshTokenUseCase.Command(login.refreshToken())))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.ACCOUNT_NOT_ACTIVE);
        assertThat(database.sessions()).allMatch(session -> session.status() == SessionStatus.REVOKED);
    }

    @Test
    void 메일_실패는_OTP_챌린지만_취소하고_계정_상태는_그대로_둔다() {
        mail.setFail(true);

        assertThatThrownBy(() -> issueOtpService.issue(new IssueOtpUseCase.Command(
                FakeAccountPorts.ACCOUNT_ID, "user@example.com", OtpPurpose.SIGN_UP
        ))).isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.MAIL_SEND_FAILED);
        assertThat(database.challenges()).singleElement()
                .extracting(challenge -> challenge.status())
                .isEqualTo(OtpChallengeStatus.CANCELLED);
        assertThat(accounts.status()).isEqualTo("ACTIVE");
        assertThat(database.sessions()).isEmpty();
    }

    @Test
    void OTP_확인은_해시가_같을_때만_검증_상태로_바꾼다() {
        issueOtpService.issue(new IssueOtpUseCase.Command(
                FakeAccountPorts.ACCOUNT_ID, "User@Example.com", OtpPurpose.LOGIN
        ));
        assertThat(database.challenges().get(0).codeHash()).isEqualTo(Digests.sha256(mail.lastCode()));
        assertThat(database.challenges().get(0).codeHash()).isNotEqualTo(mail.lastCode());

        VerifyOtpUseCase.Result result = verifyOtpService.verify(new VerifyOtpUseCase.Command(
                FakeAccountPorts.ACCOUNT_ID, "user@example.com", OtpPurpose.LOGIN, mail.lastCode()
        ));

        assertThat(result.purpose()).isEqualTo(OtpPurpose.LOGIN);
        assertThat(database.challenges()).singleElement()
                .extracting(challenge -> challenge.status())
                .isEqualTo(OtpChallengeStatus.VERIFIED);
    }

    @Test
    void 틀린_OTP는_챌린지를_유지한다() {
        issueOtpService.issue(new IssueOtpUseCase.Command(
                FakeAccountPorts.ACCOUNT_ID, "user@example.com", OtpPurpose.LOGIN
        ));

        String wrongCode = "000000".equals(mail.lastCode()) ? "000001" : "000000";
        assertThatThrownBy(() -> verifyOtpService.verify(new VerifyOtpUseCase.Command(
                FakeAccountPorts.ACCOUNT_ID, "user@example.com", OtpPurpose.LOGIN, wrongCode
        ))).isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.OTP_INVALID);
        assertThat(database.challenges()).singleElement()
                .extracting(challenge -> challenge.status())
                .isEqualTo(OtpChallengeStatus.PENDING);
    }

    @Test
    void 만료된_OTP는_취소한다() {
        issueOtpService.issue(new IssueOtpUseCase.Command(
                FakeAccountPorts.ACCOUNT_ID, "user@example.com", OtpPurpose.SIGN_UP
        ));
        clock.plus(Duration.ofMinutes(4));

        assertThatThrownBy(() -> verifyOtpService.verify(new VerifyOtpUseCase.Command(
                FakeAccountPorts.ACCOUNT_ID, "user@example.com", OtpPurpose.SIGN_UP, mail.lastCode()
        ))).isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(AuthErrorCode.OTP_EXPIRED);
        assertThat(database.challenges()).singleElement()
                .extracting(challenge -> challenge.status())
                .isEqualTo(OtpChallengeStatus.CANCELLED);
    }

    private BusinessException catchLogin(String loginId, String password) {
        try {
            loginService.login(new LoginUseCase.Command(loginId, password));
        } catch (BusinessException exception) {
            return exception;
        }
        throw new AssertionError("expected BusinessException");
    }

    private String storedText() {
        StringBuilder builder = new StringBuilder();
        database.refreshTokens().forEach(token -> builder.append(token.tokenHash()));
        database.outboxMessages().forEach(message -> builder.append(message.payload()));
        return builder.toString();
    }

    private static final class MutableClock extends Clock {
        private Instant instant;

        private MutableClock(Instant instant) {
            this.instant = instant;
        }

        private void plus(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }
}
