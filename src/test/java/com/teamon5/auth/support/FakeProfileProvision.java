package com.teamon5.auth.support;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.ProfileProvisionPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public class FakeProfileProvision implements ProfileProvisionPort {

    private BuyerProfile last;
    private boolean fail;
    private int nicknameRejections;
    private int calls;

    public void reset() {
        last = null;
        fail = false;
        nicknameRejections = 0;
        calls = 0;
    }

    public void setFail(boolean fail) {
        this.fail = fail;
    }

    /** 다음 count 번의 요청을 닉네임 중복으로 거절한다. */
    public void rejectNicknames(int count) {
        this.nicknameRejections = count;
    }

    public int calls() {
        return calls;
    }

    public BuyerProfile last() {
        return last;
    }

    @Override
    public void open(BuyerProfile profile) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new AssertionError("profile port called inside a transaction");
        }
        calls++;
        if (nicknameRejections > 0) {
            nicknameRejections--;
            throw new BusinessException(AuthErrorCode.NICKNAME_REJECTED, "forced");
        }
        if (fail) {
            throw new BusinessException(AuthErrorCode.PROFILE_SERVICE_UNAVAILABLE, "forced");
        }
        this.last = profile;
    }
}
