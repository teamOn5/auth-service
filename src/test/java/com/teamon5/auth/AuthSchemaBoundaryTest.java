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
}
