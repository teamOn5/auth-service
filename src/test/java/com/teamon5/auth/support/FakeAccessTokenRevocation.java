package com.teamon5.auth.support;

import com.teamon5.auth.application.port.out.AccessTokenRevocationPort;
import java.util.ArrayList;
import java.util.List;

public class FakeAccessTokenRevocation implements AccessTokenRevocationPort {

    private final List<String> revoked = new ArrayList<>();
    private boolean fail;

    @Override
    public synchronized void revoke(String accessTokenId) {
        if (fail) {
            throw new IllegalStateException("redis unavailable");
        }
        revoked.add(accessTokenId);
    }

    public synchronized List<String> revoked() {
        return List.copyOf(revoked);
    }

    public synchronized void setFail(boolean fail) {
        this.fail = fail;
    }

    public synchronized void reset() {
        revoked.clear();
        fail = false;
    }
}
