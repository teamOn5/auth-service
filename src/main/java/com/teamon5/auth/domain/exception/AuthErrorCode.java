package com.teamon5.auth.domain.exception;

import com.msa.common.core.error.ErrorCode;
import org.springframework.http.HttpStatus;

public enum AuthErrorCode implements ErrorCode {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "AUTH4000", "인증 요청 값이 올바르지 않습니다."),
    OTP_INVALID(HttpStatus.BAD_REQUEST, "AUTH4001", "인증 코드가 올바르지 않습니다."),
    OTP_EXPIRED(HttpStatus.BAD_REQUEST, "AUTH4002", "인증 코드가 만료되었습니다."),
    EMAIL_NOT_VERIFIED(HttpStatus.BAD_REQUEST, "AUTH4003", "이메일 인증을 먼저 완료해 주세요."),
    CURRENT_PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "AUTH4004", "현재 비밀번호가 일치하지 않습니다."),
    PASSWORD_UNCHANGED(HttpStatus.BAD_REQUEST, "AUTH4005", "새 비밀번호가 현재 비밀번호와 같습니다."),
    SOCIAL_EMAIL_REQUIRED(HttpStatus.BAD_REQUEST, "AUTH4006", "이메일 제공에 동의하고 인증된 이메일이 있는 계정으로 로그인해 주세요."),
    INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "AUTH4010", "아이디 또는 비밀번호가 일치하지 않습니다."),
    INVALID_ACCESS_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH4011", "액세스 토큰이 올바르지 않습니다."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH4012", "리프레시 토큰이 올바르지 않습니다."),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "AUTH4013", "토큰이 만료되었습니다."),
    TOKEN_REVOKED(HttpStatus.UNAUTHORIZED, "AUTH4014", "이미 폐기된 토큰입니다."),
    SOCIAL_CODE_REJECTED(HttpStatus.UNAUTHORIZED, "AUTH4015", "소셜 로그인 인증에 실패했습니다. 다시 로그인해 주세요."),
    ACCOUNT_NOT_ACTIVE(HttpStatus.FORBIDDEN, "AUTH4030", "로그인할 수 없는 계정 상태입니다."),
    OTP_NOT_FOUND(HttpStatus.NOT_FOUND, "AUTH4040", "인증 요청을 찾을 수 없습니다."),
    ACCOUNT_NOT_FOUND(HttpStatus.NOT_FOUND, "AUTH4041", "계정을 찾을 수 없습니다."),
    UNSUPPORTED_PROVIDER(HttpStatus.NOT_FOUND, "AUTH4042", "지원하지 않는 소셜 로그인입니다."),
    DUPLICATE_LOGIN_ID(HttpStatus.CONFLICT, "AUTH4090", "이미 가입된 아이디입니다."),
    NICKNAME_REJECTED(HttpStatus.CONFLICT, "AUTH4091", "이미 사용 중인 닉네임입니다."),
    DUPLICATE_EMAIL(HttpStatus.CONFLICT, "AUTH4092", "이미 가입된 이메일입니다."),
    EMAIL_SIGNED_UP_WITH_GOOGLE(HttpStatus.CONFLICT, "AUTH4093", "구글로 가입된 이메일입니다. 구글 로그인을 이용해 주세요."),
    EMAIL_SIGNED_UP_WITH_KAKAO(HttpStatus.CONFLICT, "AUTH4094", "카카오로 가입된 이메일입니다. 카카오 로그인을 이용해 주세요."),
    OTP_RESEND_TOO_SOON(HttpStatus.TOO_MANY_REQUESTS, "AUTH4290", "잠시 후 인증 코드를 다시 요청해 주세요."),
    OTP_ATTEMPTS_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "AUTH4291", "인증 시도 횟수를 넘었습니다. 인증 코드를 다시 받아 주세요."),
    ACCOUNT_SERVICE_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "AUTH5020", "계정 서비스를 확인할 수 없습니다."),
    PROFILE_SERVICE_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "AUTH5023", "프로필 서비스를 확인할 수 없습니다."),
    MAIL_SEND_FAILED(HttpStatus.BAD_GATEWAY, "AUTH5021", "인증 메일을 보내지 못했습니다."),
    AUTH_PUBLISH_FAILED(HttpStatus.BAD_GATEWAY, "AUTH5022", "인증 처리를 마치지 못했습니다. 다시 시도해 주세요."),
    TOKEN_REVOCATION_FAILED(HttpStatus.BAD_GATEWAY, "AUTH5024", "로그아웃 처리를 마치지 못했습니다."),
    SOCIAL_PROVIDER_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "AUTH5025", "소셜 로그인 서버에 연결하지 못했습니다."),
    SOCIAL_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "AUTH5030", "아직 사용할 수 없는 소셜 로그인입니다.");

    private final HttpStatus status;
    private final String code;
    private final String message;

    AuthErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }

    @Override
    public HttpStatus status() {
        return status;
    }

    @Override
    public String code() {
        return code;
    }

    @Override
    public String message() {
        return message;
    }
}
