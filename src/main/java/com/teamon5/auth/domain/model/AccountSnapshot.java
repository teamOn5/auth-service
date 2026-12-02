package com.teamon5.auth.domain.model;

public record AccountSnapshot(String accountUuid, String status) {

    public boolean allowsLogin() {
        return allowsPurchase();
    }

    public boolean allowsPurchase() {
        return "ACTIVE".equalsIgnoreCase(status);
    }

    public boolean allowsOtp() {
        return "ACTIVE".equalsIgnoreCase(status) || "PENDING".equalsIgnoreCase(status);
    }
}
