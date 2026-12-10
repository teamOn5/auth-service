package com.teamon5.auth.adaptor.out.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.AccountRegistrationPort.BuyerRegistration;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountSnapshot;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

class JdbcBuyerAccountStoreTest {

    private JdbcBuyerAccountStore store;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                "jdbc:h2:mem:identity-" + UUID.randomUUID() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
                "sa",
                ""
        );
        Flyway.configure().dataSource(dataSource).locations("classpath:db/identity").load().migrate();
        store = new JdbcBuyerAccountStore(new JdbcTemplate(dataSource));
    }

    @Test
    void 사용_중인_계정을_이메일로_찾는다() {
        AccountSnapshot buyer = store.register(new BuyerRegistration("buyer01", "Secret12!", "Buyer@Example.com"));

        assertThat(store.findActiveByEmail("buyer@example.com")).hasValueSatisfying(account -> {
            assertThat(account.accountUuid()).isEqualTo(buyer.accountUuid());
            assertThat(account.loginId()).isEqualTo("buyer01");
            assertThat(account.createdAt()).isNotNull();
        });

        store.disable(buyer.accountUuid());
        assertThat(store.findActiveByEmail("buyer@example.com")).isEmpty();
    }

    @Test
    void 비밀번호를_바꾸면_새_비밀번호로만_로그인된다() {
        AccountSnapshot buyer = store.register(new BuyerRegistration("buyer01", "Secret12!", "buyer@example.com"));

        assertThat(store.passwordMatches(buyer.accountUuid(), "Secret12!")).isTrue();
        store.changePassword(buyer.accountUuid(), "NewSecret12!");

        assertThat(store.passwordMatches(buyer.accountUuid(), "Secret12!")).isFalse();
        assertThat(store.passwordMatches(buyer.accountUuid(), "NewSecret12!")).isTrue();
        assertThat(store.verify("buyer01", "NewSecret12!")).isPresent();
        assertThat(store.verify("buyer01", "Secret12!")).isEmpty();
    }

    @Test
    void 비활성_계정의_비밀번호는_확인하거나_바꾸지_않는다() {
        AccountSnapshot buyer = store.register(new BuyerRegistration("buyer01", "Secret12!", "buyer@example.com"));
        store.disable(buyer.accountUuid());

        assertThat(store.passwordMatches(buyer.accountUuid(), "Secret12!")).isFalse();
        assertThatThrownBy(() -> store.changePassword(buyer.accountUuid(), "NewSecret12!"))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(AuthErrorCode.ACCOUNT_NOT_FOUND);
    }
}
