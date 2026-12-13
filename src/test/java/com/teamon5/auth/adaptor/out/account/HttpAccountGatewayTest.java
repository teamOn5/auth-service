package com.teamon5.auth.adaptor.out.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.teamon5.auth.domain.model.AccountSnapshot;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class HttpAccountGatewayTest {

    @Test
    void 계정_응답에서_uuid와_상태만_읽는다() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://account.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://account.test/internal/accounts/credentials/verify"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(
                        "{\"accountUuid\":\"abc\",\"status\":\"ACTIVE\",\"nickname\":\"hidden\",\"passwordHash\":\"nope\"}",
                        MediaType.APPLICATION_JSON
                ));

        HttpAccountGateway gateway = new HttpAccountGateway(builder.build(), true);
        Optional<AccountSnapshot> snapshot = gateway.verify("user-1", "secret-1");

        assertThat(snapshot).contains(new AccountSnapshot("abc", "ACTIVE"));
        server.verify();
    }

    @Test
    void 탈퇴는_계정_서비스의_탈퇴_API를_부른다() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://account.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://account.test/internal/accounts/abc/withdraw"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess());

        new HttpAccountGateway(builder.build(), true).withdraw("abc");

        server.verify();
    }
}
