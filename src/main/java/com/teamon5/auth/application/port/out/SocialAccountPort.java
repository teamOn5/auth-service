package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.SocialProvider;
import java.util.List;
import java.util.Optional;

/** 제공자 계정과 우리 계정의 연결. */
public interface SocialAccountPort {

    Optional<String> findAccountUuid(SocialProvider provider, String providerUserId);

    /** 이 계정이 소셜 로그인으로 가입됐으면 그 제공자. 일반 가입 후 연동한 계정은 비어 있다. */
    Optional<SocialProvider> findSignUpProvider(String accountUuid);

    /** 이 계정에 연결된 모든 제공자를 연결한 순서대로. */
    List<SocialProvider> findLinkedProviders(String accountUuid);

    /**
     * 이미 연결된 제공자 계정이면 아무것도 바꾸지 않는다.
     *
     * @param signedUp 이 연결을 위해 계정을 새로 만들었으면 true
     */
    void link(SocialProvider provider, String providerUserId, String accountUuid, boolean signedUp);
}
