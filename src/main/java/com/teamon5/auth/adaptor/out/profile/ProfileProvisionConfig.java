package com.teamon5.auth.adaptor.out.profile;

import com.msa.common.auth.internal.InternalTokenClientInterceptor;
import com.msa.common.auth.internal.InternalTokenSigner;
import com.teamon5.auth.application.port.out.ProfileProvisionPort;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.client.RestClient;

@Configuration
@Profile("!test")
public class ProfileProvisionConfig {

    @Bean
    @ConditionalOnExpression("'${auth.profile-service.base-url:}'.length() > 0")
    public ProfileProvisionPort httpProfileGateway(
            @Value("${auth.profile-service.base-url}") String baseUrl,
            InternalTokenSigner internalTokenSigner
    ) {
        return new HttpProfileGateway(RestClient.builder()
                .baseUrl(baseUrl.trim())
                .requestInterceptor(new InternalTokenClientInterceptor(internalTokenSigner))
                .build());
    }

    @Bean
    @ConditionalOnExpression("'${auth.profile-service.base-url:}'.length() == 0")
    public ProfileProvisionPort eurekaProfileGateway(
            DiscoveryClient discoveryClient,
            @Value("${auth.profile-service.service-id:user-profile-service}") String serviceId,
            InternalTokenSigner internalTokenSigner
    ) {
        // user-service 가 X-Internal-Token 을 ENFORCE 로 검사해도 가입이 통과하도록 서명한다.
        // 계정 헤더가 없는 호출이므로 게이트웨이의 비로그인 요청과 같은 형식(빈 계정 · 역할)으로 서명된다.
        // INTERNAL_TOKEN_SECRET 이 없으면 서명을 붙이지 않는다.
        return new EurekaProfileGateway(
                discoveryClient, serviceId, List.of(new InternalTokenClientInterceptor(internalTokenSigner))
        );
    }
}
