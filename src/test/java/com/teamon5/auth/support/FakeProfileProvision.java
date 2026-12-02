package com.teamon5.auth.support;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.ProfileProvisionPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public class FakeProfileProvision implements ProfileProvisionPort {

    private BuyerProfile last;
    private boolean fail;

    public void reset() {
        last = null;
        fail = false;
    }

    public void setFail(boolean fail) {
        this.fail = fail;
    }

    public BuyerProfile last() {
        return last;
    }

    @Override
    public void open(BuyerProfile profile) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new AssertionError("profile port called inside a transaction");
        }
        if (fail) {
            throw new BusinessException(AuthErrorCode.PROFILE_SERVICE_UNAVAILABLE, "forced");
        }
        this.last = profile;
    }
}
