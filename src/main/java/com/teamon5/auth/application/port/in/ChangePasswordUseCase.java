package com.teamon5.auth.application.port.in;

/** 로그인한 사용자가 현재 비밀번호를 확인하고 새 비밀번호로 바꾼다. */
public interface ChangePasswordUseCase {

    void change(Command command);

    record Command(String accessToken, String currentPassword, String newPassword) {
    }
}
