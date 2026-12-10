package com.teamon5.auth.domain.model;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 회원가입 입력 규칙. 웹 검증(필드별 안내)과 서비스 검증이 같은 규칙을 쓴다.
 * 메시지는 사용자에게 그대로 보여 주는 문장이다. 입력값은 메시지에 넣지 않는다.
 */
public final class SignUpPolicy {

    public static final int PASSWORD_MIN_LENGTH = 8;
    /** BCrypt 는 72바이트까지만 쓴다. */
    public static final int PASSWORD_MAX_BYTES = 72;
    public static final int PASSWORD_MIN_CHARACTER_TYPES = 3;

    public static final String LOGIN_ID_REQUIRED = "아이디를 입력해 주세요.";
    public static final String LOGIN_ID_FORMAT = "아이디는 4~50자의 영문, 숫자, 특수문자(. _ -)만 사용할 수 있습니다.";
    public static final String PASSWORD_REQUIRED = "비밀번호를 입력해 주세요.";
    public static final String PASSWORD_TOO_SHORT = "비밀번호는 " + PASSWORD_MIN_LENGTH + "자 이상이어야 합니다.";
    public static final String PASSWORD_TOO_LONG = "비밀번호는 " + PASSWORD_MAX_BYTES + "자 이하여야 합니다.";
    public static final String PASSWORD_WHITESPACE = "비밀번호에는 공백을 넣을 수 없습니다.";
    public static final String PASSWORD_COMBINATION =
            "비밀번호는 영문 대문자, 영문 소문자, 숫자, 특수문자 중 " + PASSWORD_MIN_CHARACTER_TYPES + "종류 이상을 조합해야 합니다.";
    public static final String EMAIL_REQUIRED = "이메일을 입력해 주세요.";
    public static final String EMAIL_FORMAT = "이메일 형식이 올바르지 않습니다.";
    public static final String NICKNAME_REQUIRED = "닉네임을 입력해 주세요.";
    public static final String NICKNAME_FORMAT = "닉네임은 2~20자의 한글, 영문, 숫자, _ 만 사용할 수 있습니다.";
    public static final String DISPLAY_NAME_REQUIRED = "이름을 입력해 주세요.";
    public static final String DISPLAY_NAME_TOO_LONG = "이름은 50자 이하여야 합니다.";
    public static final String CONTACT_REQUIRED = "연락처를 입력해 주세요.";
    public static final String CONTACT_FORMAT = "연락처는 줄바꿈 없이 100자 이하로 입력해 주세요.";
    public static final String ROLE_NOT_ALLOWED = "가입 유형은 MEMBER(구매자) 또는 SELLER(판매자)만 선택할 수 있습니다.";
    public static final String VERIFICATION_TOKEN_REQUIRED = "이메일 인증을 먼저 완료해 주세요.";

    private static final Pattern LOGIN_ID = Pattern.compile("[A-Za-z0-9._-]{4,50}");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    /** user-service Nickname 과 같은 규칙이다. 다르면 프로필 개설에서 실패한다. */
    private static final Pattern NICKNAME = Pattern.compile("[가-힣a-zA-Z0-9_]{2,20}");

    private SignUpPolicy() {
    }

    public record Violation(String field, String message) {
    }

    public record Input(
            String loginId,
            String password,
            String email,
            String nickname,
            String displayName,
            String contact,
            String role,
            String emailVerificationToken
    ) {
    }

    /** 어긴 규칙을 모두 돌려준다. 비어 있으면 통과다. */
    public static List<Violation> check(Input input) {
        List<Violation> violations = new ArrayList<>();
        checkLoginId(input.loginId(), violations);
        checkPassword("password", input.password(), violations);
        checkEmail(input.email(), violations);
        if (isBlank(input.nickname())) {
            violations.add(new Violation("nickname", NICKNAME_REQUIRED));
        } else if (!NICKNAME.matcher(input.nickname().trim()).matches()) {
            violations.add(new Violation("nickname", NICKNAME_FORMAT));
        }
        if (isBlank(input.displayName())) {
            violations.add(new Violation("displayName", DISPLAY_NAME_REQUIRED));
        } else if (input.displayName().trim().length() > 50) {
            violations.add(new Violation("displayName", DISPLAY_NAME_TOO_LONG));
        }
        if (isBlank(input.contact())) {
            violations.add(new Violation("contact", CONTACT_REQUIRED));
        } else if (input.contact().trim().length() > 100 || input.contact().indexOf('\n') >= 0 || input.contact().indexOf('\r') >= 0) {
            violations.add(new Violation("contact", CONTACT_FORMAT));
        }
        if (AccountRole.fromRequest(input.role()).filter(AccountRole::selfSignUpAllowed).isEmpty()) {
            violations.add(new Violation("role", ROLE_NOT_ALLOWED));
        }
        if (isBlank(input.emailVerificationToken())) {
            violations.add(new Violation("emailVerificationToken", VERIFICATION_TOKEN_REQUIRED));
        }
        return List.copyOf(violations);
    }

    private static void checkLoginId(String loginId, List<Violation> violations) {
        if (isBlank(loginId)) {
            violations.add(new Violation("loginId", LOGIN_ID_REQUIRED));
        } else if (!LOGIN_ID.matcher(loginId.trim()).matches()) {
            violations.add(new Violation("loginId", LOGIN_ID_FORMAT));
        }
    }

    /** 비밀번호 재설정·변경도 가입과 같은 비밀번호 규칙을 쓴다. field 는 안내를 붙일 요청 필드 이름이다. */
    public static List<Violation> checkPassword(String field, String password) {
        List<Violation> violations = new ArrayList<>();
        checkPassword(field, password, violations);
        return List.copyOf(violations);
    }

    private static void checkPassword(String field, String password, List<Violation> violations) {
        if (password == null || password.isEmpty()) {
            violations.add(new Violation(field, PASSWORD_REQUIRED));
            return;
        }
        if (password.length() < PASSWORD_MIN_LENGTH) {
            violations.add(new Violation(field, PASSWORD_TOO_SHORT));
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > PASSWORD_MAX_BYTES) {
            violations.add(new Violation(field, PASSWORD_TOO_LONG));
        }
        if (password.chars().anyMatch(Character::isWhitespace)) {
            violations.add(new Violation(field, PASSWORD_WHITESPACE));
        }
        if (characterTypes(password) < PASSWORD_MIN_CHARACTER_TYPES) {
            violations.add(new Violation(field, PASSWORD_COMBINATION));
        }
    }

    private static void checkEmail(String email, List<Violation> violations) {
        if (isBlank(email)) {
            violations.add(new Violation("email", EMAIL_REQUIRED));
            return;
        }
        String trimmed = email.trim();
        if (trimmed.length() > 254 || !EMAIL.matcher(trimmed).matches()) {
            violations.add(new Violation("email", EMAIL_FORMAT));
        }
    }

    /** 영문 대문자 · 영문 소문자 · 숫자 · 특수문자(영숫자와 공백이 아닌 ASCII 문자) 중 몇 종류를 썼는지. */
    static int characterTypes(String password) {
        boolean upper = false;
        boolean lower = false;
        boolean digit = false;
        boolean special = false;
        for (char c : password.toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                upper = true;
            } else if (c >= 'a' && c <= 'z') {
                lower = true;
            } else if (c >= '0' && c <= '9') {
                digit = true;
            } else if (c > ' ' && c < 127) {
                special = true;
            }
        }
        return (upper ? 1 : 0) + (lower ? 1 : 0) + (digit ? 1 : 0) + (special ? 1 : 0);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
