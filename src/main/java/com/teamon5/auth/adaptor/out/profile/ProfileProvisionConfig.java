package com.teamon5.auth.adaptor.out.profile;

import com.teamon5.auth.application.port.out.ProfileProvisionPort;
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
            @Value("${auth.profile-service.base-url}") String baseUrl
    ) {
        return new HttpProfileGateway(RestClient.builder().baseUrl(baseUrl.trim()).build());
    }

    @Bean
    @ConditionalOnExpression("'${auth.profile-service.base-url:}'.length() == 0")
    public ProfileProvisionPort eurekaProfileGateway(
            DiscoveryClient discoveryClient,
            @Value("${auth.profile-service.service-id:user-profile-service}") String serviceId
    ) {
        return new EurekaProfileGateway(discoveryClient, serviceId);
    }
}
