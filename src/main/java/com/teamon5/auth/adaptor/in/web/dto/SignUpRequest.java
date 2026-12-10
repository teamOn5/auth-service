package com.teamon5.auth.adaptor.in.web.dto;

import com.teamon5.auth.adaptor.in.web.validation.ValidSignUpRequest;
import com.teamon5.auth.domain.model.SignUpPolicy;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 입력 규칙은 {@link SignUpPolicy} 한 곳에 있다. 어긴 규칙은 400 COMMON4000 의 errors[{field, reason}] 로 한 번에 내려간다.
 */
@ValidSignUpRequest
public record SignUpRequest(
        @Schema(description = "4~50자 영문·숫자·. _ -", example = "buyer01")
        String loginId,
        @Schema(description = "8자 이상(최대 72바이트), 공백 불가, 영문 대문자·소문자·숫자·특수문자 중 3종류 이상", example = "Secret12!")
        String password,
        @Schema(example = "buyer@example.com")
        String email,
        @Schema(description = "2~20자 한글·영문·숫자·_", example = "구매자01")
        String nickname,
        @Schema(description = "50자 이하", example = "홍길동")
        String displayName,
        @Schema(description = "100자 이하, 줄바꿈 불가", example = "010-1234-5678")
        String contact,
        @Schema(description = "계정 종류. MEMBER(기본) 또는 SELLER. MANAGER 는 가입으로 만들 수 없다.",
                allowableValues = {"MEMBER", "SELLER"}, example = "MEMBER")
        String role,
        @Schema(description = "POST /api/v1/auth/signup/email-code/verify 가 준 이메일 인증 토큰. email 과 같은 주소로 받은 것이어야 한다.")
        String emailVerificationToken
) {

    public SignUpPolicy.Input toPolicyInput() {
        return new SignUpPolicy.Input(
                loginId, password, email, nickname, displayName, contact, role, emailVerificationToken
        );
    }
}
