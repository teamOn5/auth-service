package com.teamon5.auth.application.port.in;

public interface WithdrawAccountUseCase {

    void withdraw(Command command);

    record Command(String accessToken) {
    }
}
