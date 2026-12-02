package com.teamon5.auth.adaptor.out.profile;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.ProfileProvisionPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

public class HttpProfileGateway implements ProfileProvisionPort {

    private final RestClient restClient;

    public HttpProfileGateway(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public void open(BuyerProfile profile) {
        try {
            restClient.post()
                    .uri("/internal/profiles")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "accountUuid", profile.accountUuid(),
                            "nickname", profile.nickname(),
                            "displayName", profile.displayName(),
                            "contact", profile.contact()
                    ))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException exception) {
            int status = exception.getStatusCode().value();
            if (status == 409) {
                throw new BusinessException(AuthErrorCode.NICKNAME_REJECTED, "profile 409");
            }
            if (status >= 400 && status < 500) {
                throw new BusinessException(AuthErrorCode.INVALID_REQUEST, "profile status " + status);
            }
            throw new BusinessException(AuthErrorCode.PROFILE_SERVICE_UNAVAILABLE, "profile status " + status);
        } catch (RestClientException exception) {
            throw new BusinessException(AuthErrorCode.PROFILE_SERVICE_UNAVAILABLE, "profile unreachable");
        }
    }
}
