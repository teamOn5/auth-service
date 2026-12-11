package com.teamon5.auth.application.service;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.in.LoginUseCase;
import com.teamon5.auth.application.port.in.SocialLoginUseCase;
import com.teamon5.auth.application.port.out.AccountRecoveryPort;
import com.teamon5.auth.application.port.out.AccountRecoveryPort.RecoverableAccount;
import com.teamon5.auth.application.port.out.AccountRegistrationPort;
import com.teamon5.auth.application.port.out.AccountRegistrationPort.BuyerRegistration;
import com.teamon5.auth.application.port.out.AccountStatusPort;
import com.teamon5.auth.application.port.out.OAuthProviderPort;
import com.teamon5.auth.application.port.out.OAuthProviderPort.OAuthUser;
import com.teamon5.auth.application.port.out.ProfileProvisionPort;
import com.teamon5.auth.application.port.out.ProfileProvisionPort.NewProfile;
import com.teamon5.auth.application.port.out.SocialAccountPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountRole;
import com.teamon5.auth.domain.model.AccountSnapshot;
import com.teamon5.auth.domain.model.SocialProvider;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.stereotype.Service;

@Service
public class SocialLoginService implements SocialLoginUseCase {

    private static final int NICKNAME_ATTEMPTS = 3;
    private static final int NICKNAME_SUFFIX_LENGTH = 6;
    private static final int DISPLAY_NAME_MAX_LENGTH = 50;
    private static final String NICKNAME_CHARACTERS = "abcdefghijklmnopqrstuvwxyz0123456789";

    private final OAuthProviderPort oAuthProviderPort;
    private final SocialAccountPort socialAccountPort;
    private final AccountStatusPort accountStatusPort;
    private final AccountRecoveryPort accountRecoveryPort;
    private final AccountRegistrationPort accountRegistrationPort;
    private final ProfileProvisionPort profileProvisionPort;
    private final LoginService loginService;
    private final SecureRandom secureRandom = new SecureRandom();

    public SocialLoginService(
            OAuthProviderPort oAuthProviderPort,
            SocialAccountPort socialAccountPort,
            AccountStatusPort accountStatusPort,
            AccountRecoveryPort accountRecoveryPort,
            AccountRegistrationPort accountRegistrationPort,
            ProfileProvisionPort profileProvisionPort,
            LoginService loginService
    ) {
        this.oAuthProviderPort = oAuthProviderPort;
        this.socialAccountPort = socialAccountPort;
        this.accountStatusPort = accountStatusPort;
        this.accountRecoveryPort = accountRecoveryPort;
        this.accountRegistrationPort = accountRegistrationPort;
        this.profileProvisionPort = profileProvisionPort;
        this.loginService = loginService;
    }

    @Override
    public LoginUseCase.Result login(Command command) {
        SocialProvider provider = SocialProvider.fromPath(command.provider())
                .orElseThrow(() -> new BusinessException(AuthErrorCode.UNSUPPORTED_PROVIDER, "unknown provider"));
        if (command.code() == null || command.code().isBlank()) {
            throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "authorization code blank");
        }
        OAuthUser user = oAuthProviderPort.fetchUser(provider, command.code().trim());
        String accountUuid = socialAccountPort.findAccountUuid(provider, user.providerUserId())
                .orElseGet(() -> connect(provider, user));
        AccountSnapshot account = accountStatusPort.findByUuid(accountUuid)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.ACCOUNT_NOT_FOUND, "linked account missing"));
        return loginService.openSession(account);
    }

    /**
     * 처음 온 제공자 계정을 우리 계정에 붙인다. 제공자가 인증한 이메일만 믿는다.
     * 인증되지 않은 이메일을 받으면 남의 이메일을 적은 소셜 계정으로 그 계정에 들어올 수 있다.
     */
    private String connect(SocialProvider provider, OAuthUser user) {
        if (user.email() == null || user.email().isBlank() || !user.emailVerified()) {
            throw new BusinessException(AuthErrorCode.SOCIAL_EMAIL_REQUIRED, "verified email missing");
        }
        String email = EmailVerificationCodes.normalizeEmail(user.email());
        Optional<String> existing = accountRecoveryPort.findActiveByEmail(email)
                .map(RecoverableAccount::accountUuid);
        String accountUuid = existing.orElseGet(() -> signUp(provider, email, user.name()));
        socialAccountPort.link(provider, user.providerUserId(), accountUuid, existing.isEmpty());
        // 같은 제공자 계정의 요청이 먼저 연결했으면 그쪽을 따른다.
        return socialAccountPort.findAccountUuid(provider, user.providerUserId()).orElse(accountUuid);
    }

    /** 구매자로 자동 가입한다. 비밀번호는 아무도 모르는 값이라 이 계정은 소셜 로그인만 쓴다. */
    private String signUp(SocialProvider provider, String email, String name) {
        AccountSnapshot account = accountRegistrationPort.register(
                new BuyerRegistration(newLoginId(provider), unusablePassword(), email, AccountRole.MEMBER)
        );
        try {
            openProfile(account.accountUuid(), name);
        } catch (RuntimeException exception) {
            accountRegistrationPort.disable(account.accountUuid());
            if (exception instanceof BusinessException businessException) {
                throw businessException;
            }
            throw new BusinessException(AuthErrorCode.PROFILE_SERVICE_UNAVAILABLE, "profile open failed");
        }
        return account.accountUuid();
    }

    /** 닉네임은 임의로 만들고, 겹치면 다른 값으로 다시 시도한다. 연락처는 받지 못하므로 비운다. */
    private void openProfile(String accountUuid, String name) {
        for (int attempt = 1; ; attempt++) {
            String nickname = newNickname();
            try {
                profileProvisionPort.open(new NewProfile(
                        accountUuid, AccountRole.MEMBER, nickname, displayName(name, nickname), null));
                return;
            } catch (BusinessException exception) {
                if (exception.getErrorCode() != AuthErrorCode.NICKNAME_REJECTED || attempt >= NICKNAME_ATTEMPTS) {
                    throw exception;
                }
            }
        }
    }

    private String newLoginId(SocialProvider provider) {
        byte[] bytes = new byte[10];
        secureRandom.nextBytes(bytes);
        return provider.key() + "_" + HexFormat.of().formatHex(bytes);
    }

    private String unusablePassword() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String newNickname() {
        StringBuilder nickname = new StringBuilder("user");
        for (int i = 0; i < NICKNAME_SUFFIX_LENGTH; i++) {
            nickname.append(NICKNAME_CHARACTERS.charAt(secureRandom.nextInt(NICKNAME_CHARACTERS.length())));
        }
        return nickname.toString();
    }

    private static String displayName(String name, String fallback) {
        String cleaned = name == null ? "" : name.replaceAll("\\p{Cntrl}", " ").trim();
        if (cleaned.isEmpty()) {
            return fallback;
        }
        if (cleaned.length() <= DISPLAY_NAME_MAX_LENGTH) {
            return cleaned;
        }
        int end = Character.isHighSurrogate(cleaned.charAt(DISPLAY_NAME_MAX_LENGTH - 1))
                ? DISPLAY_NAME_MAX_LENGTH - 1
                : DISPLAY_NAME_MAX_LENGTH;
        return cleaned.substring(0, end).trim();
    }
}
