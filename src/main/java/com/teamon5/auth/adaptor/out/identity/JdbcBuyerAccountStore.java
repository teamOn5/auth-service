package com.teamon5.auth.adaptor.out.identity;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.AccountCredentialPort;
import com.teamon5.auth.application.port.out.AccountRegistrationPort;
import com.teamon5.auth.application.port.out.AccountStatusPort;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountRole;
import com.teamon5.auth.domain.model.AccountSnapshot;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

public class JdbcBuyerAccountStore implements AccountCredentialPort, AccountStatusPort, AccountRegistrationPort {

    static final String ACTIVE = "ACTIVE";
    static final String DISABLED = "DISABLED";

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public JdbcBuyerAccountStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public AccountSnapshot register(BuyerRegistration registration) {
        Optional<BuyerRow> existing = findByLoginId(registration.loginId());
        if (existing.isPresent()) {
            BuyerRow row = existing.get();
            if (ACTIVE.equals(row.status())) {
                throw new BusinessException(AuthErrorCode.DUPLICATE_LOGIN_ID, registration.loginId());
            }
            jdbcTemplate.update(
                    "UPDATE buyer_accounts SET password_hash = ?, email = ?, status = ?, account_role = ?, updated_at = ? WHERE account_uuid = ?",
                    passwordEncoder.encode(registration.rawPassword()),
                    registration.email(),
                    ACTIVE,
                    registration.role().name(),
                    Timestamp.from(Instant.now()),
                    row.accountUuid()
            );
            return new AccountSnapshot(row.accountUuid(), ACTIVE, registration.role());
        }
        String accountUuid = UUID.randomUUID().toString();
        Instant now = Instant.now();
        try {
            jdbcTemplate.update(
                    "INSERT INTO buyer_accounts (account_uuid, login_id, password_hash, email, status, account_role, created_at, updated_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                    accountUuid,
                    registration.loginId(),
                    passwordEncoder.encode(registration.rawPassword()),
                    registration.email(),
                    ACTIVE,
                    registration.role().name(),
                    Timestamp.from(now),
                    Timestamp.from(now)
            );
        } catch (DuplicateKeyException exception) {
            throw new BusinessException(AuthErrorCode.DUPLICATE_LOGIN_ID, registration.loginId());
        }
        return new AccountSnapshot(accountUuid, ACTIVE, registration.role());
    }

    @Override
    public void disable(String accountUuid) {
        jdbcTemplate.update(
                "UPDATE buyer_accounts SET status = ?, updated_at = ? WHERE account_uuid = ?",
                DISABLED,
                Timestamp.from(Instant.now()),
                accountUuid
        );
    }

    @Override
    public Optional<AccountSnapshot> verify(String loginId, String rawPassword) {
        return findByLoginId(loginId)
                .filter(row -> passwordEncoder.matches(rawPassword, row.passwordHash()))
                .map(row -> new AccountSnapshot(row.accountUuid(), row.status(), row.role()));
    }

    @Override
    public Optional<AccountSnapshot> findByUuid(String accountUuid) {
        return jdbcTemplate.query(
                "SELECT account_uuid, status, account_role FROM buyer_accounts WHERE account_uuid = ?",
                (rs, rowNum) -> new AccountSnapshot(
                        rs.getString("account_uuid"),
                        rs.getString("status"),
                        AccountRole.fromStored(rs.getString("account_role"))
                ),
                accountUuid
        ).stream().findFirst();
    }

    private Optional<BuyerRow> findByLoginId(String loginId) {
        return jdbcTemplate.query(
                "SELECT account_uuid, password_hash, status, account_role FROM buyer_accounts WHERE login_id = ?",
                (rs, rowNum) -> new BuyerRow(
                        rs.getString("account_uuid"),
                        rs.getString("password_hash"),
                        rs.getString("status"),
                        AccountRole.fromStored(rs.getString("account_role"))
                ),
                loginId
        ).stream().findFirst();
    }

    private record BuyerRow(String accountUuid, String passwordHash, String status, AccountRole role) {
    }
}
