package com.teamon5.auth.adaptor.out.account;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.AccountCredentialPort;
import com.teamon5.auth.application.port.out.AccountStatusPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountSnapshot;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class HttpAccountGateway implements AccountCredentialPort, AccountStatusPort {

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

    private void ensureConfigured() {
        if (!configured) {
            throw new BusinessException(AuthErrorCode.ACCOUNT_SERVICE_UNAVAILABLE, "account service base url is blank");
        }
    }

    private static Optional<AccountSnapshot> snapshot(AccountStatusBody body) {
        if (body == null || body.accountUuid() == null || body.accountUuid().isBlank()
                || body.status() == null || body.status().isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new AccountSnapshot(body.accountUuid(), body.status()));
    }

    public record AccountStatusBody(String accountUuid, String status) {
    }
}
