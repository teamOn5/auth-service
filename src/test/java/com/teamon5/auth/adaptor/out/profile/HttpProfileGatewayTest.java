package com.teamon5.auth.adaptor.out.profile;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.teamon5.auth.application.port.out.ProfileProvisionPort.BuyerProfile;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class HttpProfileGatewayTest {

    @Test
    void 연락처가_없으면_본문에서_뺀다() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://profile.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://profile.test/internal/profiles"))
                .andExpect(content().json(
                        "{\"accountUuid\":\"abc\",\"nickname\":\"user123abc\",\"displayName\":\"홍길동\"}",
                        JsonCompareMode.STRICT))
                .andRespond(withSuccess());

        new HttpProfileGateway(builder.build()).open(new BuyerProfile("abc", "user123abc", "홍길동", null));

        server.verify();
    }
}
