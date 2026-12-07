package com.teamon5.auth.domain.model;

public record AccountSnapshot(String accountUuid, String status, AccountRole role) {

    public AccountSnapshot {
        role = role == null ? AccountRole.MEMBER : role;
    }

    public AccountSnapshot(String accountUuid, String status) {
        this(accountUuid, status, AccountRole.MEMBER);
    }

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
