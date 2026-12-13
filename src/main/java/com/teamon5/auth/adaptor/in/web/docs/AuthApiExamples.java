package com.teamon5.auth.adaptor.in.web.docs;

/**
 * Swagger 예시 드롭다운 값. 고르면 본문이 채워지고, 이름의 괄호는 기대 응답이다.
 * 가입 흐름 예시는 이메일 코드 요청 → 코드 확인 → 가입 순서로 같은 이메일을 쓴다.
 */
final class AuthApiExamples {

    static final String BEARER = "bearerAuth";

    static final String EMAIL_CODE = """
            { "email": "buyer@example.com" }
            """;

    static final String EMAIL_CODE_INVALID = """
            { "email": "buyer-example.com" }
            """;

    static final String EMAIL_VERIFY = """
            { "email": "buyer@example.com", "code": "123456" }
            """;

    static final String EMAIL_VERIFY_INVALID_FORMAT = """
            { "email": "buyer@example.com", "code": "12ab" }
            """;

    static final String SIGN_UP_MEMBER = """
            {
              "loginId": "buyer01",
              "password": "Secret12!",
              "email": "buyer@example.com",
              "nickname": "구매자01",
              "displayName": "홍길동",
              "contact": "010-1234-5678",
              "role": "MEMBER",
              "emailVerificationToken": "코드 확인 응답의 verificationToken"
            }
            """;

    static final String SIGN_UP_SELLER = """
            {
              "loginId": "seller01",
              "password": "Secret12!",
              "email": "seller@example.com",
              "nickname": "판매자01",
              "displayName": "김판매",
              "contact": "010-9876-5432",
              "role": "SELLER",
              "emailVerificationToken": "코드 확인 응답의 verificationToken"
            }
            """;

    static final String SIGN_UP_INVALID = """
            {
              "loginId": "a",
              "password": "short",
              "email": "buyer@example.com",
              "nickname": "구매자01",
              "displayName": "홍길동",
              "contact": "010-1234-5678",
              "role": "MANAGER",
              "emailVerificationToken": ""
            }
            """;

    static final String LOGIN_MEMBER = """
            { "loginId": "buyer01", "password": "Secret12!" }
            """;

    static final String LOGIN_SELLER = """
            { "loginId": "seller01", "password": "Secret12!" }
            """;

    static final String LOGIN_WRONG_PASSWORD = """
            { "loginId": "buyer01", "password": "Wrong12!!" }
            """;

    static final String REFRESH = """
            { "refreshToken": "로그인 응답의 refreshToken" }
            """;

    static final String OTP_LOGIN = """
            {
              "accountUuid": "로그인 응답의 accountUuid",
              "email": "buyer@example.com",
              "purpose": "LOGIN"
            }
            """;

    static final String OTP_SIGN_UP = """
            {
              "accountUuid": "로그인 응답의 accountUuid",
              "email": "buyer@example.com",
              "purpose": "SIGN_UP"
            }
            """;

    static final String OTP_VERIFY_LOGIN = """
            {
              "accountUuid": "로그인 응답의 accountUuid",
              "email": "buyer@example.com",
              "purpose": "LOGIN",
              "code": "123456"
            }
            """;

    private AuthApiExamples() {
    }

    static final String RECOVERY_EMAIL_CODE = """
            { "email": "buyer@example.com" }
            """;

    static final String RECOVERY_EMAIL_UNKNOWN = """
            { "email": "nobody@example.com" }
            """;

    static final String RECOVERY_EMAIL_VERIFY = """
            { "email": "buyer@example.com", "code": "123456" }
            """;

    static final String PASSWORD_RESET = """
            {
              "email": "buyer@example.com",
              "resetToken": "코드 확인 응답의 resetToken",
              "newPassword": "NewSecret12!"
            }
            """;

    static final String PASSWORD_RESET_WEAK = """
            {
              "email": "buyer@example.com",
              "resetToken": "코드 확인 응답의 resetToken",
              "newPassword": "short"
            }
            """;

    static final String PASSWORD_CHANGE = """
            { "currentPassword": "Secret12!", "newPassword": "NewSecret12!" }
            """;

    static final String PASSWORD_CHANGE_WRONG_CURRENT = """
            { "currentPassword": "Wrong12!!", "newPassword": "NewSecret12!" }
            """;

    static final String SOCIAL_LOGIN = """
            { "code": "리다이렉트 주소의 code 값" }
            """;
}
