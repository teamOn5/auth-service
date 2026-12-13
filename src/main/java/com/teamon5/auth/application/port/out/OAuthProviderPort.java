package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.SocialProvider;

public interface OAuthProviderPort {

    /** 인가 코드를 제공자 토큰으로 바꾸고 사용자 정보를 읽는다. */
    OAuthUser fetchUser(SocialProvider provider, String code);

    /** email 과 name 은 사용자가 동의하지 않으면 null 이다. */
    record OAuthUser(String providerUserId, String email, boolean emailVerified, String name) {
    }
}
