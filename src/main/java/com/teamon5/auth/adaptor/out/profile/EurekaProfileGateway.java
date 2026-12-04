package com.teamon5.auth.adaptor.out.profile;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.ProfileProvisionPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.web.client.RestClient;

public class EurekaProfileGateway implements ProfileProvisionPort {

    private final DiscoveryClient discoveryClient;
    private final String serviceId;

    public EurekaProfileGateway(DiscoveryClient discoveryClient, String serviceId) {
        this.discoveryClient = discoveryClient;
        this.serviceId = serviceId;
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
        new HttpProfileGateway(RestClient.builder().baseUrl(instance.getUri().toString()).build()).open(profile);
    }
}
