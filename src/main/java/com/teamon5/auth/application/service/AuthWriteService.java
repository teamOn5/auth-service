package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.AccessTokenRevocationPort;
import com.teamon5.auth.application.port.out.AuthEventStore;
import com.teamon5.auth.application.port.out.OtpChallengeStore;
import com.teamon5.auth.application.port.out.OutboxStore;
import com.teamon5.auth.application.port.out.RefreshTokenStore;
import com.teamon5.auth.application.port.out.SessionStore;
import com.teamon5.auth.application.port.out.TokenProviderPort;
import com.teamon5.auth.application.port.out.TokenProviderPort.IssuedTokenPair;
import com.teamon5.auth.application.port.out.TokenProviderPort.RefreshClaims;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountRole;
import com.teamon5.auth.domain.model.AccountSnapshot;
import com.teamon5.auth.domain.model.AuthEvent;
import com.teamon5.auth.domain.model.AuthSession;
import com.teamon5.auth.domain.model.Digests;
import com.teamon5.auth.domain.model.OtpChallenge;
import com.teamon5.auth.domain.model.OtpPurpose;
import com.teamon5.auth.domain.model.OutboxMessage;
import com.teamon5.auth.domain.model.RefreshToken;
import com.teamon5.auth.domain.model.SessionStatus;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class AuthWriteService {

    private static final Logger log = LoggerFactory.getLogger(AuthWriteService.class);

    private final SessionStore sessionStore;
    private final RefreshTokenStore refreshTokenStore;
    private final OtpChallengeStore otpChallengeStore;
    private final AuthEventStore authEventStore;
    private final OutboxStore outboxStore;
    private final TokenProviderPort tokenProviderPort;
    private final AccessTokenRevocationPort accessTokenRevocationPort;
    private final Clock clock;

    public AuthWriteService(
            SessionStore sessionStore,
            RefreshTokenStore refreshTokenStore,
            OtpChallengeStore otpChallengeStore,
            AuthEventStore authEventStore,
            OutboxStore outboxStore,
            TokenProviderPort tokenProviderPort,
            AccessTokenRevocationPort accessTokenRevocationPort,
            Clock clock
    ) {
        this.sessionStore = sessionStore;
        this.refreshTokenStore = refreshTokenStore;
        this.otpChallengeStore = otpChallengeStore;
        this.authEventStore = authEventStore;
        this.outboxStore = outboxStore;
        this.tokenProviderPort = tokenProviderPort;
        this.accessTokenRevocationPort = accessTokenRevocationPort;
        this.clock = clock;
    }

    @Transactional
    public IssuedLogin persistLogin(String accountUuid, AccountRole role) {
        Instant now = Instant.now(clock);
        IssuedTokenPair tokens = tokenProviderPort.issue(accountUuid, role);
        // 세션은 refresh 토큰이 살아 있는 동안 유지한다. access 만료는 JWT exp 로 따로 검사한다.
        AuthSession session = AuthSession.open(accountUuid, tokens.accessTokenId(), now, tokens.refreshExpiresAt());
        RefreshToken refreshToken = RefreshToken.issue(
                tokens.refreshTokenId(),
                session.id(),
                accountUuid,
                Digests.sha256(tokens.refreshToken()),
                tokens.refreshExpiresAt(),
                now
        );
        AuthEvent event = AuthEvent.loggedIn(accountUuid, session.id(), now);
        sessionStore.save(session);
        refreshTokenStore.save(refreshToken);
        authEventStore.save(event);
        outboxStore.save(OutboxMessage.from(event));
        return new IssuedLogin(session.id(), accountUuid, role, tokens);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public IssuedLogin rotate(String rawRefreshToken, AccountSnapshot account) {
        Instant now = Instant.now(clock);
        RefreshToken current = refreshTokenStore.findByTokenHash(Digests.sha256(rawRefreshToken))
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN, "refresh hash not found"));
        RefreshClaims claims = tokenProviderPort.parseRefresh(rawRefreshToken);
        if (!current.accountUuid().equals(claims.accountUuid()) || !current.id().equals(claims.tokenId())) {
            throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN, "refresh claims mismatch");
        }
        if (current.revoked()) {
            // 이미 쓴 refresh 가 다시 왔다. 탈취로 보고 세션과 지금 access 토큰을 함께 끊는다.
            sessionStore.findById(current.sessionId())
                    .ifPresent(session -> revokeAccessAfterCommit(session.accessTokenId()));
            revokeSessionInThisTransaction(current.sessionId(), current.accountUuid(), now);
            throw new BusinessException(AuthErrorCode.TOKEN_REVOKED, "refresh already revoked");
        }
        if (!current.expiresAt().isAfter(now)) {
            refreshTokenStore.revoke(current.id(), now);
            throw new BusinessException(AuthErrorCode.TOKEN_EXPIRED, "refresh expired");
        }
        AuthSession session = sessionStore.findById(current.sessionId())
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN, "session missing"));
        if (session.status() == SessionStatus.REVOKED || !session.activeAt(now)) {
            revokeAccessAfterCommit(session.accessTokenId());
            revokeSessionInThisTransaction(session.id(), session.accountUuid(), now);
            throw new BusinessException(AuthErrorCode.TOKEN_REVOKED, "session inactive");
        }
        if (account == null || !account.accountUuid().equals(current.accountUuid()) || !account.allowsLogin()) {
            revokeAccessAfterCommit(session.accessTokenId());
            revokeSessionInThisTransaction(session.id(), session.accountUuid(), now);
            throw new BusinessException(AuthErrorCode.ACCOUNT_NOT_ACTIVE, account == null ? "account missing" : account.status());
        }
        // role 은 refresh claim 이 아니라 지금 계정 저장소 값을 쓴다. 역할 변경이 다음 갱신에 반영된다.
        IssuedTokenPair tokens = tokenProviderPort.issue(current.accountUuid(), account.role());
        sessionStore.updateAccessToken(session.id(), tokens.accessTokenId(), tokens.refreshExpiresAt());
        refreshTokenStore.revoke(current.id(), now);
        refreshTokenStore.save(RefreshToken.issue(
                tokens.refreshTokenId(),
                session.id(),
                current.accountUuid(),
                Digests.sha256(tokens.refreshToken()),
                tokens.refreshExpiresAt(),
                now
        ));
        AuthEvent event = AuthEvent.refreshed(current.accountUuid(), session.id(), now);
        authEventStore.save(event);
        outboxStore.save(OutboxMessage.from(event));
        return new IssuedLogin(session.id(), current.accountUuid(), account.role(), tokens);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public LogoutOutcome logout(String accessToken) {
        Instant now = Instant.now(clock);
        var claims = tokenProviderPort.parseAccess(accessToken);
        AuthSession session = sessionStore.findByAccessTokenId(claims.tokenId())
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_ACCESS_TOKEN, "session missing"));
        if (!session.accountUuid().equals(claims.accountUuid())) {
            throw new BusinessException(AuthErrorCode.INVALID_ACCESS_TOKEN, "access subject mismatch");
        }
        if (session.status() == SessionStatus.REVOKED) {
            return new LogoutOutcome(claims.tokenId(), false);
        }
        sessionStore.revokeSession(session.id(), now);
        refreshTokenStore.revokeActiveBySessionId(session.id(), now);
        AuthEvent event = AuthEvent.loggedOut(session.accountUuid(), session.id(), now);
        authEventStore.save(event);
        outboxStore.save(OutboxMessage.from(event));
        return new LogoutOutcome(claims.tokenId(), true);
    }

    @Transactional
    public OtpChallenge issueOtp(OtpChallenge challenge) {
        otpChallengeStore.cancelPending(challenge.accountUuid(), challenge.purpose(), challenge.createdAt());
        otpChallengeStore.save(challenge);
        AuthEvent event = AuthEvent.otpIssued(challenge.accountUuid(), challenge.id(), challenge.createdAt());
        authEventStore.save(event);
        outboxStore.save(OutboxMessage.from(event));
        return challenge;
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public String verifyOtp(String accountUuid, String email, OtpPurpose purpose, String codeHash) {
        Instant now = Instant.now(clock);
        OtpChallenge challenge = otpChallengeStore.findPending(accountUuid, email, purpose)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.OTP_NOT_FOUND, "pending otp missing"));
        if (challenge.expired(now)) {
            otpChallengeStore.cancel(challenge.id(), now);
            AuthEvent event = AuthEvent.otpCancelled(challenge.accountUuid(), challenge.id(), now);
            authEventStore.save(event);
            outboxStore.save(OutboxMessage.from(event));
            throw new BusinessException(AuthErrorCode.OTP_EXPIRED, "otp expired");
        }
        if (!challenge.matches(codeHash)) {
            throw new BusinessException(AuthErrorCode.OTP_INVALID, "otp hash mismatch");
        }
        otpChallengeStore.markVerified(challenge.id(), now);
        AuthEvent event = AuthEvent.otpVerified(accountUuid, challenge.id(), now);
        authEventStore.save(event);
        outboxStore.save(OutboxMessage.from(event));
        return challenge.id();
    }

    /**
     * 비밀번호가 바뀐 계정의 세션을 끊는다. keepSessionId 가 있으면 그 세션(변경을 요청한 기기)만 남긴다.
     * access 토큰은 커밋 뒤 블랙리스트에 남긴다. 폐기한 세션 수를 돌려준다.
     */
    @Transactional
    public int revokeSessions(String accountUuid, String keepSessionId) {
        Instant now = Instant.now(clock);
        int revoked = 0;
        for (AuthSession session : sessionStore.findActiveByAccountUuid(accountUuid)) {
            if (session.id().equals(keepSessionId)) {
                continue;
            }
            revokeSessionInThisTransaction(session.id(), accountUuid, now);
            revokeAccessAfterCommit(session.accessTokenId());
            revoked++;
        }
        return revoked;
    }

    /**
     * 탈퇴한 계정의 세션을 모두 끊고 탈퇴 이벤트를 남긴다. 계정 상태는 호출한 쪽이 계정 저장소에서 먼저 바꾼다.
     */
    @Transactional
    public void withdraw(String accountUuid) {
        revokeSessions(accountUuid, null);
        AuthEvent event = AuthEvent.accountWithdrawn(accountUuid, Instant.now(clock));
        authEventStore.save(event);
        outboxStore.save(OutboxMessage.from(event));
    }

    private void revokeSessionInThisTransaction(String sessionId, String accountUuid, Instant revokedAt) {
        sessionStore.revokeSession(sessionId, revokedAt);
        refreshTokenStore.revokeActiveBySessionId(sessionId, revokedAt);
        AuthEvent event = AuthEvent.sessionRevoked(accountUuid, sessionId, revokedAt);
        authEventStore.save(event);
        outboxStore.save(OutboxMessage.from(event));
    }

    /**
     * 세션 폐기가 커밋된 뒤 access 토큰을 gateway 블랙리스트에 남긴다.
     * 이 경로는 이미 401·403 으로 끝나므로 Redis 실패는 응답을 바꾸지 않고 로그만 남긴다.
     * 남지 못한 토큰은 access 만료(최대 accessTtl)까지 gateway 를 통과할 수 있다.
     */
    private void revokeAccessAfterCommit(String accessTokenId) {
        if (accessTokenId == null) {
            return;
        }
        Runnable write = () -> {
            try {
                accessTokenRevocationPort.revoke(accessTokenId);
            } catch (RuntimeException exception) {
                log.error("access token revocation write failed. jti={}", accessTokenId, exception);
            }
        };
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            write.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                write.run();
            }
        });
    }

    public record LogoutOutcome(String accessTokenId, boolean revokedNow) {
    }

    public record IssuedLogin(String sessionId, String accountUuid, AccountRole role, IssuedTokenPair tokens) {
    }
}
