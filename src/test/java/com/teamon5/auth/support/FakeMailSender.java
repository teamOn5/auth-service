package com.teamon5.auth.support;

import com.teamon5.auth.application.port.out.MailSenderPort;
import com.teamon5.auth.domain.model.OtpPurpose;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public class FakeMailSender implements MailSenderPort {

    private boolean fail;
    private String lastCode;
    private int calls;

    public void reset() {
        fail = false;
        lastCode = null;
        calls = 0;
    }

    public void setFail(boolean fail) {
        this.fail = fail;
    }

    public String lastCode() {
        return lastCode;
    }

    public int calls() {
        return calls;
    }

    @Override
    public void sendOtp(String email, OtpPurpose purpose, String rawCode) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new AssertionError("mail called inside a transaction");
        }
        calls++;
        lastCode = rawCode;
        if (fail) {
            throw new IllegalStateException("smtp down");
        }
    }
}
