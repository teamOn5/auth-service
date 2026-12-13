package com.teamon5.auth.adaptor.out.account;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.AccountCredentialPort;
import com.teamon5.auth.application.port.out.AccountDetailPort;
import com.teamon5.auth.application.port.out.AccountRecoveryPort;
import com.teamon5.auth.application.port.out.AccountRegistrationPort;
import com.teamon5.auth.application.port.out.AccountRegistrationPort.BuyerRegistration;
import com.teamon5.auth.application.port.out.AccountStatusPort;
import com.teamon5.auth.application.port.out.AccountWithdrawalPort;
import com.teamon5.auth.application.port.out.SocialAccountPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountRole;
import com.teamon5.auth.domain.model.AccountSnapshot;
import com.teamon5.auth.domain.model.SocialProvider;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
@ConditionalOnExpression("'${auth.account-service.base-url:}'.length() > 0")
public class HttpAccountGateway
        implements AccountCredentialPort, AccountStatusPort, AccountRegistrationPort, AccountRecoveryPort,
        SocialAccountPort, AccountWithdrawalPort, AccountDetailPort {

    private final RestClient restClient;
    private final boolean configured;

    @Autowired
    public HttpAccountGateway(
            @Value("${auth.account-service.base-url:}") String baseUrl
    ) {
        if (baseUrl == null || baseUrl.isBlank()) {
            this.restClient = RestClient.create();
            this.configured = false;
            return;
        }
        this.restClient = RestClient.builder().baseUrl(baseUrl.trim()).build();
        this.configured = true;
    }

    HttpAccountGateway(RestClient restClient, boolean configured) {
        this.restClient = restClient;
        this.configured = configured;
    }

    @Override
    public Optional<AccountSnapshot> verify(String loginId, String rawPassword) {
        ensureConfigured();
        try {
            AccountStatusBody body = restClient.post()
                    .uri("/internal/accounts/credentials/verify")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("loginId", loginId, "password", rawPassword))
                    .retrieve()
                    .body(AccountStatusBody.class);
            return snapshot(body);
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 401 || exception.getStatusCode().value() == 404) {
                return Optional.empty();
            }
            throw new BusinessException(
                    AuthErrorCode.ACCOUNT_SERVICE_UNAVAILABLE,
                    "account verify status " + exception.getStatusCode().value()
            );
        } catch (RestClientException exception) {
            throw new BusinessException(AuthErrorCode.ACCOUNT_SERVICE_UNAVAILABLE, "account verify unreachable");
        }
    }

    @Override
    public Optional<AccountSnapshot> findByUuid(String accountUuid) {
        ensureConfigured();
        try {
            AccountStatusBody body = restClient.get()
                    .uri("/internal/accounts/{accountUuid}/status", accountUuid)
                    .retrieve()
                    .body(AccountStatusBody.class);
            return snapshot(body);
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404) {
                return Optional.empty();
            }
            throw new BusinessException(
                    AuthErrorCode.ACCOUNT_SERVICE_UNAVAILABLE,
                    "account status http " + exception.getStatusCode().value()
            );
        } catch (RestClientException exception) {
            throw new BusinessException(AuthErrorCode.ACCOUNT_SERVICE_UNAVAILABLE, "account status unreachable");
        }
    }

    @Override
    public AccountSnapshot register(BuyerRegistration registration) {
        ensureConfigured();
        try {
            AccountStatusBody body = restClient.post()
                    .uri("/internal/accounts")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "loginId", registration.loginId(),
                            "password", registration.rawPassword(),
                            "email", registration.email(),
                            "role", registration.role().name()
                    ))
                    .retrieve()
                    .body(AccountStatusBody.class);
            return snapshot(body).orElseThrow(() -> new BusinessException(
                    AuthErrorCode.ACCOUNT_SERVICE_UNAVAILABLE,
                    "account register body empty"
            ));
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 409) {
                throw new BusinessException(AuthErrorCode.DUPLICATE_LOGIN_ID, "account register 409");
            }
            throw new BusinessException(
                    AuthErrorCode.ACCOUNT_SERVICE_UNAVAILABLE,
                    "account register status " + exception.getStatusCode().value()
            );
        } catch (RestClientException exception) {
            throw new BusinessException(AuthErrorCode.ACCOUNT_SERVICE_UNAVAILABLE, "account register unreachable");
        }
    }

    @Override
    public void disable(String accountUuid) {
        ensureConfigured();
        try {
            restClient.post()
                    .uri("/internal/accounts/{accountUuid}/disable", accountUuid)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            throw new BusinessException(AuthErrorCode.ACCOUNT_SERVICE_UNAVAILABLE, "account disable failed");
        }
    }

    @Override
    public void withdraw(String accountUuid) {
        ensureConfigured();
        try {
            restClient.post()
                    .uri("/internal/accounts/{accountUuid}/withdraw", accountUuid)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException exception) {
            throw new BusinessException(AuthErrorCode.ACCOUNT_SERVICE_UNAVAILABLE, "account withdraw failed");
        }
    }

    /**
     * 계정 서비스는 이메일 조회 API가 없다. 중복은 등록 시 409로만 알 수 있으므로 여기서는 막지 않는다.
     * 계정 서비스로 옮길 때 조회 API를 연결해야 한다.
     */
    @Override
    public boolean emailRegistered(String email) {
        return false;
    }

    private void ensureConfigured() {
        if (!configured) {
            throw new BusinessException(AuthErrorCode.ACCOUNT_SERVICE_UNAVAILABLE, "account service base url is blank");
        }
    }

    // 외부 계정 서비스에는 아이디 찾기·비밀번호 변경·소셜 연결 API 가 정해져 있지 않다. 호출하지 않고 실패로 알린다.
    @Override
    public Optional<RecoverableAccount> findActiveByEmail(String email) {
        throw recoveryUnsupported();
    }

    @Override
    public boolean passwordMatches(String accountUuid, String rawPassword) {
        throw recoveryUnsupported();
    }

    @Override
    public void changePassword(String accountUuid, String rawPassword) {
        throw recoveryUnsupported();
    }

    @Override
    public Optional<String> findAccountUuid(SocialProvider provider, String providerUserId) {
        throw recoveryUnsupported();
    }

    @Override
    public Optional<SocialProvider> findSignUpProvider(String accountUuid) {
        throw recoveryUnsupported();
    }

    @Override
    public List<SocialProvider> findLinkedProviders(String accountUuid) {
        throw recoveryUnsupported();
    }

    @Override
    public Optional<AccountDetail> findDetail(String accountUuid) {
        throw recoveryUnsupported();
    }

    @Override
    public void link(SocialProvider provider, String providerUserId, String accountUuid, boolean signedUp) {
        throw recoveryUnsupported();
    }

    private static BusinessException recoveryUnsupported() {
        return new BusinessException(AuthErrorCode.ACCOUNT_SERVICE_UNAVAILABLE, "account recovery not supported");
    }

    private static Optional<AccountSnapshot> snapshot(AccountStatusBody body) {
        if (body == null || body.accountUuid() == null || body.accountUuid().isBlank()
                || body.status() == null || body.status().isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new AccountSnapshot(body.accountUuid(), body.status(), AccountRole.fromStored(body.role())));
    }

    public record AccountStatusBody(String accountUuid, String status, String role) {
    }
}
