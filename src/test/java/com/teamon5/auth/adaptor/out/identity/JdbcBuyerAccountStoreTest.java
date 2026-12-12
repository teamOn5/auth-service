package com.teamon5.auth.adaptor.out.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.msa.common.core.error.BusinessException;
import com.teamon5.auth.application.port.out.AccountRegistrationPort.BuyerRegistration;
import com.teamon5.auth.domain.exception.AuthErrorCode;
import com.teamon5.auth.domain.model.AccountSnapshot;
import com.teamon5.auth.domain.model.SocialProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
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
    void 계정_상세를_가입한_그대로_찾는다() {
        AccountSnapshot buyer = store.register(new BuyerRegistration("buyer01", "Secret12!", "Buyer@Example.com"));

        assertThat(store.findDetail(buyer.accountUuid())).hasValueSatisfying(detail -> {
            assertThat(detail.accountUuid()).isEqualTo(buyer.accountUuid());
            assertThat(detail.loginId()).isEqualTo("buyer01");
            assertThat(detail.email()).isEqualTo("Buyer@Example.com");
            assertThat(detail.createdAt()).isNotNull();
        });
        assertThat(store.findDetail(UUID.randomUUID().toString())).isEmpty();
    }

    @Test
    void 계정에_연결된_제공자를_모두_찾는다() {
        AccountSnapshot buyer = store.register(new BuyerRegistration("buyer01", "Secret12!", "buyer@example.com"));
        AccountSnapshot other = store.register(new BuyerRegistration("buyer02", "Secret12!", "other@example.com"));
        store.link(SocialProvider.GOOGLE, "google-1", buyer.accountUuid(), false);
        store.link(SocialProvider.KAKAO, "kakao-1", buyer.accountUuid(), false);
        store.link(SocialProvider.KAKAO, "kakao-2", other.accountUuid(), true);

        assertThat(store.findLinkedProviders(buyer.accountUuid()))
                .containsExactly(SocialProvider.GOOGLE, SocialProvider.KAKAO);
        assertThat(store.findLinkedProviders(UUID.randomUUID().toString())).isEmpty();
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

    @Test
    void 탈퇴하면_로그인과_아이디_재사용은_막고_같은_이메일로는_새로_가입한다() {
        AccountSnapshot buyer = store.register(new BuyerRegistration("buyer01", "Secret12!", "buyer@example.com"));
        store.link(SocialProvider.KAKAO, "k-1", buyer.accountUuid(), false);

        store.withdraw(buyer.accountUuid());
        store.withdraw(buyer.accountUuid());

        assertThat(store.findByUuid(buyer.accountUuid())).hasValueSatisfying(account ->
                assertThat(account.status()).isEqualTo("WITHDRAWN"));
        assertThat(store.verify("buyer01", "Secret12!")).hasValueSatisfying(account ->
                assertThat(account.allowsLogin()).isFalse());
        assertThat(store.findAccountUuid(SocialProvider.KAKAO, "k-1")).isEmpty();
        assertThatThrownBy(() -> store.register(new BuyerRegistration("buyer01", "Secret12!", "new@example.com")))
                .isInstanceOf(BusinessException.class)
                .extracting(exception -> ((BusinessException) exception).getErrorCode())
                .isEqualTo(AuthErrorCode.DUPLICATE_LOGIN_ID);
        AccountSnapshot again = store.register(new BuyerRegistration("buyer02", "Secret12!", "buyer@example.com"));
        assertThat(again.accountUuid()).isNotEqualTo(buyer.accountUuid());
    }

    @Test
    void 가입_중_비활성화된_아이디는_같은_계정으로_다시_가입한다() {
        AccountSnapshot buyer = store.register(new BuyerRegistration("buyer01", "Secret12!", "buyer@example.com"));
        store.disable(buyer.accountUuid());

        AccountSnapshot again = store.register(new BuyerRegistration("buyer01", "Secret12!", "buyer@example.com"));

        assertThat(again.accountUuid()).isEqualTo(buyer.accountUuid());
        assertThat(again.status()).isEqualTo("ACTIVE");
    }

    @Test
    void 제공자_계정은_처음_연결한_계정에_남는다() {
        store.link(SocialProvider.GOOGLE, "g-1", "11111111-1111-1111-1111-111111111111", true);
        store.link(SocialProvider.GOOGLE, "g-1", "22222222-2222-2222-2222-222222222222", true);

        assertThat(store.findAccountUuid(SocialProvider.GOOGLE, "g-1"))
                .contains("11111111-1111-1111-1111-111111111111");
        assertThat(store.findAccountUuid(SocialProvider.KAKAO, "g-1")).isEmpty();
    }

    @Test
    void 소셜로_가입한_계정만_가입_제공자를_가진다() {
        store.link(SocialProvider.KAKAO, "k-1", "11111111-1111-1111-1111-111111111111", true);
        store.link(SocialProvider.GOOGLE, "g-1", "11111111-1111-1111-1111-111111111111", false);
        store.link(SocialProvider.GOOGLE, "g-2", "22222222-2222-2222-2222-222222222222", false);

        assertThat(store.findSignUpProvider("11111111-1111-1111-1111-111111111111"))
                .contains(SocialProvider.KAKAO);
        assertThat(store.findSignUpProvider("22222222-2222-2222-2222-222222222222")).isEmpty();
    }

    @Test
    void 같은_제공자_계정을_동시에_연결해도_하나만_남는다() throws Exception {
        int threads = 8;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<?>> results = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                String accountUuid = UUID.randomUUID().toString();
                results.add(pool.submit(() -> {
                    start.await();
                    store.link(SocialProvider.KAKAO, "k-1", accountUuid, true);
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> result : results) {
                result.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(store.findAccountUuid(SocialProvider.KAKAO, "k-1")).isPresent();
    }
}
