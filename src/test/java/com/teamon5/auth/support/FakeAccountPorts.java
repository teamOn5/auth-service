package com.teamon5.auth.support;

import com.teamon5.auth.application.port.out.AccountCredentialPort;
import com.teamon5.auth.application.port.out.AccountStatusPort;
import com.teamon5.auth.domain.model.AccountSnapshot;
import java.util.Optional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public class FakeAccountPorts implements AccountCredentialPort, AccountStatusPort {

    public static final String ACCOUNT_ID = "11111111-1111-1111-1111-111111111111";

    private String password = "secret-1";
    private String status = "ACTIVE";
    private boolean present = true;
    private String lastPassword;
    private int verifyCalls;

    public void reset() {
        password = "secret-1";
        status = "ACTIVE";
        present = true;
        lastPassword = null;
        verifyCalls = 0;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setPresent(boolean present) {
        this.present = present;
    }

    public String lastPassword() {
        return lastPassword;
    }

    public int verifyCalls() {
        return verifyCalls;
    }

    public String status() {
        return status;
    }

    @Override
    public Optional<AccountSnapshot> verify(String loginId, String rawPassword) {
        assertOutsideTransaction();
        verifyCalls++;
        lastPassword = rawPassword;
        if (!present || rawPassword == null || !rawPassword.equals(password)) {
            return Optional.empty();
        }
        return Optional.of(new AccountSnapshot(ACCOUNT_ID, status));
    }

    @Override
    public Optional<AccountSnapshot> findByUuid(String accountUuid) {
        assertOutsideTransaction();
        if (!present || !ACCOUNT_ID.equals(accountUuid)) {
            return Optional.empty();
        }
        return Optional.of(new AccountSnapshot(ACCOUNT_ID, status));
    }

    private static void assertOutsideTransaction() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new AssertionError("account port called inside a transaction");
        }
    }
}
