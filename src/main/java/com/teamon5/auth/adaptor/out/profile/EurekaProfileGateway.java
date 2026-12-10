package com.teamon5.auth.adaptor.out.profile;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.ProfileProvisionPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.web.client.RestClient;

public class EurekaProfileGateway implements ProfileProvisionPort {

    private final DiscoveryClient discoveryClient;
    private final String serviceId;
    private final List<ClientHttpRequestInterceptor> interceptors;

    public EurekaProfileGateway(DiscoveryClient discoveryClient, String serviceId) {
        this(discoveryClient, serviceId, List.of());
    }

    /** interceptors: 내부 토큰 서명 등 서비스 간 호출에만 붙일 인터셉터. */
    public EurekaProfileGateway(
            DiscoveryClient discoveryClient,
            String serviceId,
            List<ClientHttpRequestInterceptor> interceptors
    ) {
        this.discoveryClient = discoveryClient;
        this.serviceId = serviceId;
        this.interceptors = List.copyOf(interceptors);
    }

    @Override
    public void open(BuyerProfile profile) {
        List<ServiceInstance> instances = discoveryClient.getInstances(serviceId);
        if (instances.isEmpty()) {
            throw new BusinessException(
                    AuthErrorCode.PROFILE_SERVICE_UNAVAILABLE,
                    serviceId + " is not registered"
            );
        }
        ServiceInstance instance = instances.get(ThreadLocalRandom.current().nextInt(instances.size()));
        RestClient client = RestClient.builder()
                .baseUrl(instance.getUri().toString())
                .requestInterceptors(list -> list.addAll(interceptors))
                .build();
        new HttpProfileGateway(client).open(profile);
    }
}
