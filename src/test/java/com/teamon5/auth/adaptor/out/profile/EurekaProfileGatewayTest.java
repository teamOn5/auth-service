package com.teamon5.auth.adaptor.out.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.msa.common.core.error.BusinessException;
import com.sun.net.httpserver.HttpServer;
import com.teamon5.auth.application.port.out.ProfileProvisionPort.BuyerProfile;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;

class EurekaProfileGatewayTest {

    @Test
    void 등록된_프로필_서비스로_계정을_연다() throws Exception {
        AtomicReference<String> body = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/internal/profiles", exchange -> {
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            EurekaProfileGateway gateway = new EurekaProfileGateway(
                    instances(new DefaultServiceInstance(
                            "user-profile", "user-profile-service", "127.0.0.1", port, false)),
                    "user-profile-service"
            );

            gateway.open(new BuyerProfile("account-1", "구매자", "구매 회원", "010-1111-2222"));

            assertThat(body.get()).contains("account-1").contains("구매자");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void 등록이_없으면_프로필_서비스를_사용할_수_없다() {
        EurekaProfileGateway gateway = new EurekaProfileGateway(instances(), "user-profile-service");

        assertThatThrownBy(() -> gateway.open(new BuyerProfile("account-1", "구매자", "구매 회원", "010")))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(AuthErrorCode.PROFILE_SERVICE_UNAVAILABLE);
    }

    private static DiscoveryClient instances(ServiceInstance... instances) {
        List<ServiceInstance> found = List.of(instances);
        return new DiscoveryClient() {
            @Override
            public String description() {
                return "test";
            }

            @Override
            public List<ServiceInstance> getInstances(String serviceId) {
                return "user-profile-service".equals(serviceId) ? found : List.of();
            }

            @Override
            public List<String> getServices() {
                return List.of("user-profile-service");
            }
        };
    }
}
