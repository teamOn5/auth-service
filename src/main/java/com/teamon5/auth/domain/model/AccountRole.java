package com.teamon5.auth.domain.model;

import java.util.Locale;
import java.util.Optional;

/**
 * 계정 종류. 가입 화면에서는 MEMBER, SELLER 만 고를 수 있고 MANAGER 는 개발자가 직접 만든다.
 */
public enum AccountRole {
    MEMBER,
    SELLER,
    MANAGER;

    public boolean selfSignUpAllowed() {
        return this != MANAGER;
    }

    /**
     * 가입 요청 값. 비어 있으면 MEMBER, 모르는 값이면 empty.
     */
    public static Optional<AccountRole> fromRequest(String value) {
        if (value == null || value.isBlank()) {
            return Optional.of(MEMBER);
        }
        try {
            return Optional.of(valueOf(value.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }

    /**
     * 저장된 값이나 토큰 claim. 비어 있거나 모르는 값은 가장 낮은 권한인 MEMBER 로 본다.
     */
    public static AccountRole fromStored(String value) {
        return fromRequest(value).orElse(MEMBER);
    }
}
