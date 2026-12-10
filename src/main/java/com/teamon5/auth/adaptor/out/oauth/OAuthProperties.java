package com.teamon5.auth.adaptor.out.oauth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** 구글·카카오 앱 설정. 키가 비어 있는 제공자는 쓸 수 없다. */
@ConfigurationProperties(prefix = "auth.oauth")
public record OAuthProperties(Client google, Client kakao) {

    public OAuthProperties {
        google = google == null ? Client.empty() : google;
        kakao = kakao == null ? Client.empty() : kakao;
    }

    /** redirectUri 는 프론트가 인가 코드를 받을 때 쓴 주소와 같아야 한다. */
    public record Client(String clientId, String clientSecret, String redirectUri) {

        static Client empty() {
            return new Client(null, null, null);
        }
    }
}
