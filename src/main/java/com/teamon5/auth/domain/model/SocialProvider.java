package com.teamon5.auth.domain.model;

import java.util.Locale;
import java.util.Optional;

public enum SocialProvider {
    GOOGLE,
    KAKAO;

    /** 경로 값(google, kakao)을 읽는다. */
    public static Optional<SocialProvider> fromPath(String value) {
        for (SocialProvider provider : values()) {
            if (provider.key().equals(value)) {
                return Optional.of(provider);
            }
        }
        return Optional.empty();
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
