package com.teamon5.auth.adaptor.in.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record SocialLoginRequest(
        @NotBlank(message = "인가 코드를 보내 주세요.")
        @Schema(description = "구글·카카오 로그인 후 리다이렉트 주소의 code 값. 한 번만 쓸 수 있다")
        String code
) {
}
