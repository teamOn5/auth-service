package com.teamon5.auth.application.port.in;

import com.teamon5.auth.domain.model.SocialProvider;
import java.time.Instant;
import java.util.List;

public interface GetMyAccountUseCase {

    MyAccount get(Query query);

    record Query(String accessToken) {
    }

    /**
     * @param socialProvider  소셜 로그인으로 가입했으면 그 제공자, 일반 가입이면 null
     * @param socialProviders 연결된 모든 제공자. 일반 가입 후 연동한 제공자도 들어간다
     */
    record MyAccount(
            String loginId,
            String email,
            Instant createdAt,
            SocialProvider socialProvider,
            List<SocialProvider> socialProviders
    ) {
    }
}
