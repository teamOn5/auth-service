package com.teamon5.auth.support;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.OAuthProviderPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.SocialProvider;
import java.util.HashMap;
import java.util.Map;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 등록한 인가 코드에만 사용자를 돌려준다. */
public class FakeOAuthProvider implements OAuthProviderPort {

    private final Map<String, OAuthUser> users = new HashMap<>();

    public void reset() {
        users.clear();
    }

    public void register(SocialProvider provider, String code, OAuthUser user) {
        users.put(provider + ":" + code, user);
    }

    @Override
    public OAuthUser fetchUser(SocialProvider provider, String code) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new AssertionError("oauth provider called inside a transaction");
        }
        OAuthUser user = users.get(provider + ":" + code);
        if (user == null) {
            throw new BusinessException(AuthErrorCode.SOCIAL_CODE_REJECTED, "unknown code");
        }
        return user;
    }
}
