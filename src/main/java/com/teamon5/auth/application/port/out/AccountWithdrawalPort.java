package com.teamon5.auth.application.port.out;

public interface AccountWithdrawalPort {

    /**
     * 계정을 탈퇴(WITHDRAWN) 상태로 바꾸고 소셜 연결을 끊는다. 이미 탈퇴한 계정이면 아무것도 바꾸지 않는다.
     * 탈퇴한 계정의 아이디는 다시 쓸 수 없고, 이메일과 소셜 계정으로는 새로 가입할 수 있다.
     */
    void withdraw(String accountUuid);
}
