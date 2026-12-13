package com.teamon5.auth.adaptor.in.web.dto;

import com.teamon5.auth.application.port.in.GetMyAccountUseCase.MyAccount;
import com.teamon5.auth.domain.model.SocialProvider;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;

public record MyAccountResponse(
        @Schema(description = "로그인 아이디", example = "buyer01") String loginId,
        @Schema(description = "가입 이메일", example = "buyer@example.com") String email,
        @Schema(description = "가입 시각(UTC)", example = "2026-12-01T03:00:00Z") Instant createdAt,
        @Schema(description = "소셜 로그인으로 가입했으면 그 제공자, 일반 가입이면 null",
                example = "KAKAO", nullable = true) String socialProvider,
        @Schema(description = "연결된 소셜 제공자. 일반 가입 후 연동한 제공자도 들어간다",
                example = "[\"KAKAO\"]") List<String> socialProviders
) {

    public static MyAccountResponse from(MyAccount account) {
        return new MyAccountResponse(
                account.loginId(),
                account.email(),
                account.createdAt(),
                account.socialProvider() == null ? null : account.socialProvider().name(),
                account.socialProviders().stream().map(SocialProvider::name).toList()
        );
    }
}
