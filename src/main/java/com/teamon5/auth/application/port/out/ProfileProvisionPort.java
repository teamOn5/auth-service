package com.teamon5.auth.application.port.out;

public interface ProfileProvisionPort {

    void open(BuyerProfile profile);

    record BuyerProfile(String accountUuid, String nickname, String displayName, String contact) {
    }
}
