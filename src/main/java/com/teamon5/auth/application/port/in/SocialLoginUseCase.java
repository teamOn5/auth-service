package com.teamon5.auth.application.port.in;

/** 구글·카카오 인가 코드로 로그인한다. 처음 온 사용자는 가입시키거나 같은 이메일의 계정에 연동한다. */
public interface SocialLoginUseCase {

    LoginUseCase.Result login(Command command);

    record Command(String provider, String code) {
    }
}
