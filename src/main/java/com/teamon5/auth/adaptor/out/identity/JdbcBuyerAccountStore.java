package com.teamon5.auth.adaptor.out.identity;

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
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

public class JdbcBuyerAccountStore
        implements AccountCredentialPort, AccountStatusPort, AccountRegistrationPort, AccountRecoveryPort,
        SocialAccountPort, AccountWithdrawalPort, AccountDetailPort {

    static final String ACTIVE = "ACTIVE";
    static final String DISABLED = "DISABLED";
    static final String WITHDRAWN = "WITHDRAWN";

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public JdbcBuyerAccountStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** V3 마이그레이션의 ACTIVE 이메일 유니크 인덱스 이름. 중복 키 예외가 어느 제약인지 가른다. */
    static final String ACTIVE_EMAIL_INDEX = "uk_buyer_accounts_active_email";

    @Override
    public AccountSnapshot register(BuyerRegistration registration) {
        Optional<BuyerRow> existing = findByLoginId(registration.loginId());
        // 가입 중 실패로 비활성화된 아이디만 다시 쓴다. 탈퇴한 계정을 살리면 탈퇴 전 주문·프로필이 새 가입자에게 붙는다.
        if (existing.isPresent() && !DISABLED.equals(existing.get().status())) {
            throw new BusinessException(AuthErrorCode.DUPLICATE_LOGIN_ID, registration.loginId());
        }
        if (emailRegistered(registration.email())) {
            throw new BusinessException(AuthErrorCode.DUPLICATE_EMAIL, "email in use");
        }
        try {
            return existing.isPresent() ? reactivate(existing.get(), registration) : insert(registration);
        } catch (DuplicateKeyException exception) {
            // 조회와 저장 사이에 같은 아이디나 이메일이 먼저 들어온 경우다.
            if (String.valueOf(exception.getMessage()).toLowerCase(Locale.ROOT).contains(ACTIVE_EMAIL_INDEX)) {
                throw new BusinessException(AuthErrorCode.DUPLICATE_EMAIL, "email in use");
            }
            throw new BusinessException(AuthErrorCode.DUPLICATE_LOGIN_ID, registration.loginId());
        }
    }

    @Override
    public boolean emailRegistered(String email) {
        Integer count = jdbcTemplate.queryForObject(
                // active_email 은 ACTIVE 계정의 LOWER(email) 이다(V3). 유니크 인덱스를 그대로 탄다.
                "SELECT COUNT(*) FROM buyer_accounts WHERE active_email = LOWER(?)",
                Integer.class,
                email.trim()
        );
        return count != null && count > 0;
    }

    private AccountSnapshot reactivate(BuyerRow row, BuyerRegistration registration) {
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

    private AccountSnapshot insert(BuyerRegistration registration) {
        String accountUuid = UUID.randomUUID().toString();
        Instant now = Instant.now();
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
    public void withdraw(String accountUuid) {
        jdbcTemplate.update(
                "UPDATE buyer_accounts SET status = ?, updated_at = ? WHERE account_uuid = ? AND status <> ?",
                WITHDRAWN,
                Timestamp.from(Instant.now()),
                accountUuid,
                WITHDRAWN
        );
        jdbcTemplate.update("DELETE FROM social_accounts WHERE account_uuid = ?", accountUuid);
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

    @Override
    public Optional<AccountDetail> findDetail(String accountUuid) {
        return jdbcTemplate.query(
                "SELECT account_uuid, login_id, email, created_at FROM buyer_accounts WHERE account_uuid = ?",
                (rs, rowNum) -> new AccountDetail(
                        rs.getString("account_uuid"),
                        rs.getString("login_id"),
                        rs.getString("email"),
                        rs.getTimestamp("created_at").toInstant()
                ),
                accountUuid
        ).stream().findFirst();
    }

    @Override
    public Optional<RecoverableAccount> findActiveByEmail(String email) {
        return jdbcTemplate.query(
                "SELECT account_uuid, login_id, created_at FROM buyer_accounts WHERE active_email = LOWER(?)",
                (rs, rowNum) -> new RecoverableAccount(
                        rs.getString("account_uuid"),
                        rs.getString("login_id"),
                        rs.getTimestamp("created_at").toInstant()
                ),
                email.trim()
        ).stream().findFirst();
    }

    @Override
    public boolean passwordMatches(String accountUuid, String rawPassword) {
        return jdbcTemplate.query(
                "SELECT password_hash FROM buyer_accounts WHERE account_uuid = ? AND status = ?",
                (rs, rowNum) -> rs.getString("password_hash"),
                accountUuid,
                ACTIVE
        ).stream().findFirst().filter(hash -> passwordEncoder.matches(rawPassword, hash)).isPresent();
    }

    @Override
    public void changePassword(String accountUuid, String rawPassword) {
        int updated = jdbcTemplate.update(
                "UPDATE buyer_accounts SET password_hash = ?, updated_at = ? WHERE account_uuid = ? AND status = ?",
                passwordEncoder.encode(rawPassword),
                Timestamp.from(Instant.now()),
                accountUuid,
                ACTIVE
        );
        if (updated == 0) {
            throw new BusinessException(AuthErrorCode.ACCOUNT_NOT_FOUND, "active account missing");
        }
    }

    @Override
    public Optional<String> findAccountUuid(SocialProvider provider, String providerUserId) {
        return jdbcTemplate.query(
                "SELECT account_uuid FROM social_accounts WHERE provider = ? AND provider_user_id = ?",
                (rs, rowNum) -> rs.getString("account_uuid"),
                provider.name(),
                providerUserId
        ).stream().findFirst();
    }

    @Override
    public Optional<SocialProvider> findSignUpProvider(String accountUuid) {
        return jdbcTemplate.query(
                "SELECT provider FROM social_accounts WHERE account_uuid = ? AND signed_up = TRUE",
                (rs, rowNum) -> SocialProvider.valueOf(rs.getString("provider")),
                accountUuid
        ).stream().findFirst();
    }

    @Override
    public List<SocialProvider> findLinkedProviders(String accountUuid) {
        return jdbcTemplate.query(
                "SELECT provider FROM social_accounts WHERE account_uuid = ? ORDER BY created_at, provider",
                (rs, rowNum) -> SocialProvider.valueOf(rs.getString("provider")),
                accountUuid
        );
    }

    @Override
    public void link(SocialProvider provider, String providerUserId, String accountUuid, boolean signedUp) {
        try {
            jdbcTemplate.update(
                    "INSERT INTO social_accounts (provider, provider_user_id, account_uuid, signed_up, created_at) VALUES (?, ?, ?, ?, ?)",
                    provider.name(),
                    providerUserId,
                    accountUuid,
                    signedUp,
                    Timestamp.from(Instant.now())
            );
        } catch (DuplicateKeyException exception) {
            // 같은 제공자 계정을 다른 요청이 먼저 연결했다. 기존 연결을 그대로 둔다.
        }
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
