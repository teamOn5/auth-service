package com.teamon5.auth.application.port.in;

public interface LogoutUseCase {

    void logout(Command command);

    record Command(String accessToken) {
    }
}
