package com.teamon5.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class AuthSchemaBoundaryTest {

    @Test
    void 인증_스키마에_비밀번호_프로필_관리자_컬럼이_없다() throws Exception {
        String sql = new ClassPathResource("db/migration/V1__create_cmd_auth.sql")
                .getContentAsString(StandardCharsets.UTF_8)
                .toLowerCase();
        assertThat(sql).contains("auth_session", "refresh_token", "otp_challenge", "auth_event", "auth_outbox");
        assertThat(sql).doesNotContain("password_hash", "nickname", "user_profile", "manager", "shop_name");
    }

    @Test
    void 구매자_계정은_비밀번호만_가지고_프로필_컬럼은_없다() throws Exception {
        String sql = new ClassPathResource("db/identity/V1__create_buyer_account.sql")
                .getContentAsString(StandardCharsets.UTF_8)
                .toLowerCase();
        assertThat(sql).contains("buyer_accounts", "password_hash", "login_id", "email", "status");
        assertThat(sql).doesNotContain("nickname", "display_name", "contact", "shop_name", "manager");
    }
}
