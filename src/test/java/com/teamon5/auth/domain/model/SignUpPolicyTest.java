package com.teamon5.auth.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SignUpPolicyTest {

    private static SignUpPolicy.Input input(String password) {
        return new SignUpPolicy.Input("buyer01", password, "buyer@example.com", "구매자01", "홍길동",
                "010-1234-5678", "MEMBER", "token");
    }

    private static List<String> passwordMessages(String password) {
        return SignUpPolicy.check(input(password)).stream()
                .filter(v -> v.field().equals("password"))
                .map(SignUpPolicy.Violation::message)
                .toList();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Secret12", "secret12!", "SECRET12!", "Secret!!", "Abcdefg1", "aB3$aB3$"})
    void 세_종류_이상_조합한_8자_이상_비밀번호는_통과한다(String password) {
        assertThat(SignUpPolicy.check(input(password))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"secret123", "SECRETONLY", "12345678!!", "abcdefgh", "abc!@#$%"})
    void 두_종류_이하면_조합_안내를_준다(String password) {
        assertThat(passwordMessages(password)).containsExactly(SignUpPolicy.PASSWORD_COMBINATION);
    }

    @Test
    void 짧으면서_조합도_부족하면_두_안내를_모두_준다() {
        assertThat(passwordMessages("abc1"))
                .containsExactly(SignUpPolicy.PASSWORD_TOO_SHORT, SignUpPolicy.PASSWORD_COMBINATION);
    }

    @Test
    void 공백_비밀번호와_72바이트_초과를_막는다() {
        assertThat(passwordMessages("Secret 12!")).containsExactly(SignUpPolicy.PASSWORD_WHITESPACE);
        assertThat(passwordMessages("Aa1!" + "a".repeat(69))).containsExactly(SignUpPolicy.PASSWORD_TOO_LONG);
        assertThat(passwordMessages("Aa1!" + "a".repeat(68))).isEmpty();
    }

    @Test
    void 빈_비밀번호는_입력_안내만_준다() {
        assertThat(passwordMessages("")).containsExactly(SignUpPolicy.PASSWORD_REQUIRED);
        assertThat(passwordMessages(null)).containsExactly(SignUpPolicy.PASSWORD_REQUIRED);
    }

    @Test
    void 모든_필드가_비면_필드마다_입력_안내를_준다() {
        List<SignUpPolicy.Violation> violations = SignUpPolicy.check(
                new SignUpPolicy.Input(null, null, " ", "", null, "", null, null));
        assertThat(violations).extracting(SignUpPolicy.Violation::field)
                .containsExactly("loginId", "password", "email", "nickname", "displayName", "contact",
                        "emailVerificationToken");
        assertThat(violations).extracting(SignUpPolicy.Violation::message)
                .containsExactly(SignUpPolicy.LOGIN_ID_REQUIRED, SignUpPolicy.PASSWORD_REQUIRED,
                        SignUpPolicy.EMAIL_REQUIRED, SignUpPolicy.NICKNAME_REQUIRED,
                        SignUpPolicy.DISPLAY_NAME_REQUIRED, SignUpPolicy.CONTACT_REQUIRED,
                        SignUpPolicy.VERIFICATION_TOKEN_REQUIRED);
    }

    @Test
    void 관리자_역할과_닉네임_형식을_막는다() {
        List<SignUpPolicy.Violation> violations = SignUpPolicy.check(new SignUpPolicy.Input(
                "buyer01", "Secret12!", "buyer@example.com", "닉 네임", "홍길동", "010", "MANAGER", "token"));
        assertThat(violations).extracting(SignUpPolicy.Violation::message)
                .containsExactly(SignUpPolicy.NICKNAME_FORMAT, SignUpPolicy.ROLE_NOT_ALLOWED);
    }
}
