package com.teamon5.auth.support;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.AccountCredentialPort;
import com.teamon5.auth.application.port.out.AccountDetailPort;
import com.teamon5.auth.application.port.out.AccountRecoveryPort;
import com.teamon5.auth.application.port.out.AccountRegistrationPort;
import com.teamon5.auth.application.port.out.AccountStatusPort;
import com.teamon5.auth.application.port.out.AccountWithdrawalPort;
import com.teamon5.auth.application.port.out.SocialAccountPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountRole;
import com.teamon5.auth.domain.model.AccountSnapshot;
import com.teamon5.auth.domain.model.SocialProvider;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.transaction.support.TransactionSynchronizationManager;

public class FakeAccountPorts
        implements AccountCredentialPort, AccountStatusPort, AccountRegistrationPort, AccountRecoveryPort,
        SocialAccountPort, AccountWithdrawalPort, AccountDetailPort {

    public static final String ACCOUNT_ID = "11111111-1111-1111-1111-111111111111";
    public static final Instant JOINED_AT = Instant.parse("2026-12-01T00:00:00Z");
    public static final String DEFAULT_LOGIN_ID = "user-1";
    public static final String DEFAULT_EMAIL = "user-1@example.com";

    private final Map<String, Registered> buyers = new HashMap<>();
    private final Map<String, String> socialLinks = new LinkedHashMap<>();
    private final Map<String, SocialProvider> socialSignUps = new HashMap<>();
    private String password = "secret-1";
    private String status = "ACTIVE";
    private AccountRole role = AccountRole.MEMBER;
    private boolean present = true;
    private String lastPassword;
    private int verifyCalls;

    public void reset() {
        buyers.clear();
        socialLinks.clear();
        socialSignUps.clear();
        password = "secret-1";
        status = "ACTIVE";
        role = AccountRole.MEMBER;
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

    public void setRole(AccountRole role) {
        this.role = role;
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

    public String statusByLoginId(String loginId) {
        Registered row = buyers.get(loginId);
        return row == null ? null : row.status;
    }

    public AccountRole roleByLoginId(String loginId) {
        Registered row = buyers.get(loginId);
        return row == null ? null : row.role;
    }

    public String statusOf(String accountUuid) {
        if (ACCOUNT_ID.equals(accountUuid)) {
            return status;
        }
        return buyers.values().stream()
                .filter(row -> row.accountUuid.equals(accountUuid))
                .map(row -> row.status)
                .findFirst()
                .orElse(null);
    }

    @Override
    public AccountSnapshot register(BuyerRegistration registration) {
        assertOutsideTransaction();
        Registered existing = buyers.get(registration.loginId());
        if ("user-1".equals(registration.loginId()) || (existing != null && !"DISABLED".equals(existing.status))) {
            throw new BusinessException(AuthErrorCode.DUPLICATE_LOGIN_ID, registration.loginId());
        }
        if (emailRegistered(registration.email())) {
            throw new BusinessException(AuthErrorCode.DUPLICATE_EMAIL, "email in use");
        }
        String accountUuid = existing == null ? UUID.randomUUID().toString() : existing.accountUuid;
        buyers.put(registration.loginId(), new Registered(
                accountUuid,
                registration.rawPassword(),
                "ACTIVE",
                registration.email(),
                registration.role()
        ));
        return new AccountSnapshot(accountUuid, "ACTIVE", registration.role());
    }

    @Override
    public boolean emailRegistered(String email) {
        return buyers.values().stream()
                .anyMatch(row -> "ACTIVE".equals(row.status) && row.email.equalsIgnoreCase(email.trim()));
    }

    @Override
    public void disable(String accountUuid) {
        assertOutsideTransaction();
        if (ACCOUNT_ID.equals(accountUuid)) {
            status = "DISABLED";
            return;
        }
        buyers.replaceAll((loginId, row) -> row.accountUuid.equals(accountUuid)
                ? new Registered(row.accountUuid, row.password, "DISABLED", row.email, row.role)
                : row);
    }

    @Override
    public synchronized void withdraw(String accountUuid) {
        assertOutsideTransaction();
        if (ACCOUNT_ID.equals(accountUuid)) {
            status = "WITHDRAWN";
        }
        buyers.replaceAll((loginId, row) -> row.accountUuid.equals(accountUuid)
                ? new Registered(row.accountUuid, row.password, "WITHDRAWN", row.email, row.role)
                : row);
        socialLinks.values().removeIf(accountUuid::equals);
        socialSignUps.remove(accountUuid);
    }

    @Override
    public Optional<AccountSnapshot> verify(String loginId, String rawPassword) {
        assertOutsideTransaction();
        verifyCalls++;
        lastPassword = rawPassword;
        Registered registered = buyers.get(loginId);
        if (registered != null) {
            if (rawPassword == null || !rawPassword.equals(registered.password)) {
                return Optional.empty();
            }
            return Optional.of(new AccountSnapshot(registered.accountUuid, registered.status, registered.role));
        }
        if (!present || rawPassword == null || !rawPassword.equals(password)) {
            return Optional.empty();
        }
        return Optional.of(new AccountSnapshot(ACCOUNT_ID, status, role));
    }

    @Override
    public Optional<AccountSnapshot> findByUuid(String accountUuid) {
        assertOutsideTransaction();
        Optional<Registered> registered = buyers.values().stream()
                .filter(row -> row.accountUuid.equals(accountUuid))
                .findFirst();
        if (registered.isPresent()) {
            return Optional.of(new AccountSnapshot(
                    registered.get().accountUuid, registered.get().status, registered.get().role));
        }
        if (!present || !ACCOUNT_ID.equals(accountUuid)) {
            return Optional.empty();
        }
        return Optional.of(new AccountSnapshot(ACCOUNT_ID, status, role));
    }

    @Override
    public Optional<AccountDetail> findDetail(String accountUuid) {
        assertOutsideTransaction();
        Optional<AccountDetail> registered = buyers.entrySet().stream()
                .filter(entry -> entry.getValue().accountUuid.equals(accountUuid))
                .map(entry -> new AccountDetail(accountUuid, entry.getKey(), entry.getValue().email, JOINED_AT))
                .findFirst();
        if (registered.isPresent() || !present || !ACCOUNT_ID.equals(accountUuid)) {
            return registered;
        }
        return Optional.of(new AccountDetail(ACCOUNT_ID, DEFAULT_LOGIN_ID, DEFAULT_EMAIL, JOINED_AT));
    }

    @Override
    public Optional<RecoverableAccount> findActiveByEmail(String email) {
        assertOutsideTransaction();
        return buyers.entrySet().stream()
                .filter(entry -> "ACTIVE".equals(entry.getValue().status))
                .filter(entry -> entry.getValue().email.equalsIgnoreCase(email.trim()))
                .map(entry -> new RecoverableAccount(entry.getValue().accountUuid, entry.getKey(), JOINED_AT))
                .findFirst();
    }

    @Override
    public boolean passwordMatches(String accountUuid, String rawPassword) {
        assertOutsideTransaction();
        if (ACCOUNT_ID.equals(accountUuid)) {
            return present && "ACTIVE".equals(status) && password.equals(rawPassword);
        }
        return buyers.values().stream()
                .anyMatch(row -> row.accountUuid.equals(accountUuid)
                        && "ACTIVE".equals(row.status)
                        && row.password.equals(rawPassword));
    }

    @Override
    public synchronized void changePassword(String accountUuid, String rawPassword) {
        assertOutsideTransaction();
        if (ACCOUNT_ID.equals(accountUuid) && present && "ACTIVE".equals(status)) {
            password = rawPassword;
            return;
        }
        String loginId = buyers.entrySet().stream()
                .filter(entry -> entry.getValue().accountUuid.equals(accountUuid))
                .filter(entry -> "ACTIVE".equals(entry.getValue().status))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow(() -> new BusinessException(AuthErrorCode.ACCOUNT_NOT_FOUND, "active account missing"));
        Registered row = buyers.get(loginId);
        buyers.put(loginId, new Registered(row.accountUuid, rawPassword, row.status, row.email, row.role));
    }

    public int accountCount() {
        return buyers.size();
    }

    @Override
    public synchronized Optional<String> findAccountUuid(SocialProvider provider, String providerUserId) {
        assertOutsideTransaction();
        return Optional.ofNullable(socialLinks.get(provider + ":" + providerUserId));
    }

    @Override
    public synchronized void link(
            SocialProvider provider, String providerUserId, String accountUuid, boolean signedUp
    ) {
        assertOutsideTransaction();
        if (socialLinks.putIfAbsent(provider + ":" + providerUserId, accountUuid) == null && signedUp) {
            socialSignUps.put(accountUuid, provider);
        }
    }

    @Override
    public synchronized List<SocialProvider> findLinkedProviders(String accountUuid) {
        assertOutsideTransaction();
        return socialLinks.entrySet().stream()
                .filter(entry -> entry.getValue().equals(accountUuid))
                .map(entry -> SocialProvider.valueOf(entry.getKey().substring(0, entry.getKey().indexOf(':'))))
                .toList();
    }

    @Override
    public synchronized Optional<SocialProvider> findSignUpProvider(String accountUuid) {
        assertOutsideTransaction();
        return Optional.ofNullable(socialSignUps.get(accountUuid));
    }

    private static void assertOutsideTransaction() {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new AssertionError("account port called inside a transaction");
        }
    }

    private record Registered(String accountUuid, String password, String status, String email, AccountRole role) {
    }
}
