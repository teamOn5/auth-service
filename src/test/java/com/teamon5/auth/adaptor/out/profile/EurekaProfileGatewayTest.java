package com.teamon5.auth.adaptor.out.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.msa.common.auth.internal.InternalToken;
import com.msa.common.auth.internal.InternalTokenClientInterceptor;
import com.msa.common.auth.internal.InternalTokenSigner;
import com.msa.common.core.error.BusinessException;
import com.sun.net.httpserver.HttpServer;
import com.teamon5.auth.application.port.out.ProfileProvisionPort.NewProfile;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountRole;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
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

            gateway.open(new NewProfile("account-1", AccountRole.MEMBER, "구매자", "구매 회원", "010-1111-2222"));

            assertThat(body.get()).contains("account-1").contains("구매자").contains("\"accountRole\":\"MEMBER\"");
        } finally {
            server.stop(0);
        }
    }

    @Test
    void 내부_토큰_키가_있으면_게이트웨이_형식으로_서명해_호출한다() throws Exception {
        String secret = "auth-service-test-internal-token-secret-32b!";
        AtomicReference<String> token = new AtomicReference<>();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/internal/profiles", exchange -> {
            token.set(exchange.getRequestHeaders().getFirst("X-Internal-Token"));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            InternalTokenSigner signer = new InternalTokenSigner(
                    new InternalToken(secret, Clock.systemUTC(), Duration.ofSeconds(60)));
            EurekaProfileGateway gateway = new EurekaProfileGateway(
                    instances(new DefaultServiceInstance(
                            "user-profile", "user-profile-service", "127.0.0.1", port, false)),
                    "user-profile-service",
                    List.of(new InternalTokenClientInterceptor(signer))
            );

            gateway.open(new NewProfile("account-1", AccountRole.MEMBER, "구매자", "구매 회원", "010-1111-2222"));

            // gateway-server InternalTokenSigner 형식: v1.{epoch초}.{base64url(HMAC-SHA256(secret, "v1\n시각\n계정\n역할"))}
            // 계정 헤더가 없는 호출이라 계정 · 역할은 빈 값으로 서명된다(게이트웨이 비로그인 요청과 같다).
            String[] parts = token.get().split("\\.");
            assertThat(parts).hasSize(3);
            assertThat(parts[0]).isEqualTo("v1");
            long issuedAt = Long.parseLong(parts[1]);
            assertThat(Math.abs(issuedAt - Instant.now().getEpochSecond())).isLessThanOrEqualTo(5);
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            String expected = Base64.getUrlEncoder().withoutPadding().encodeToString(
                    mac.doFinal(("v1\n" + issuedAt + "\n\n").getBytes(StandardCharsets.UTF_8)));
            assertThat(parts[2]).isEqualTo(expected);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void 내부_토큰_키가_없으면_서명_없이_호출한다() throws Exception {
        AtomicReference<String> token = new AtomicReference<>("unset");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/internal/profiles", exchange -> {
            token.set(exchange.getRequestHeaders().getFirst("X-Internal-Token"));
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try {
            EurekaProfileGateway gateway = new EurekaProfileGateway(
                    instances(new DefaultServiceInstance(
                            "user-profile", "user-profile-service", "127.0.0.1", server.getAddress().getPort(), false)),
                    "user-profile-service",
                    List.of(new InternalTokenClientInterceptor(new InternalTokenSigner(null)))
            );

            gateway.open(new NewProfile("account-1", AccountRole.MEMBER, "구매자", "구매 회원", "010"));

            assertThat(token.get()).isNull();
        } finally {
            server.stop(0);
        }
    }

    @Test
    void 등록이_없으면_프로필_서비스를_사용할_수_없다() {
        EurekaProfileGateway gateway = new EurekaProfileGateway(instances(), "user-profile-service");

        assertThatThrownBy(() -> gateway.open(new NewProfile("account-1", AccountRole.MEMBER, "구매자", "구매 회원", "010")))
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
