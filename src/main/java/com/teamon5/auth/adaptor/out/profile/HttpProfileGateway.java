package com.teamon5.auth.adaptor.out.profile;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.ProfileProvisionPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import java.util.LinkedHashMap;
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
    public void open(NewProfile profile) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("accountUuid", profile.accountUuid());
        body.put("accountRole", profile.role().name());
        body.put("nickname", profile.nickname());
        body.put("displayName", profile.displayName());
        // 소셜 자동 가입은 연락처가 없다.
        if (profile.contact() != null) {
            body.put("contact", profile.contact());
        }
        try {
            restClient.post()
                    .uri("/internal/profiles")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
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
