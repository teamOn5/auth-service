package com.teamon5.auth.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AccountRecoveryServiceTest {

    @Test
    void 아이디는_앞쪽_절반만_보이고_최소_2자는_보인다() {
        assertThat(AccountRecoveryService.maskLoginId("abcd")).isEqualTo("ab**");
        assertThat(AccountRecoveryService.maskLoginId("abcde")).isEqualTo("ab***");
        assertThat(AccountRecoveryService.maskLoginId("buyer01")).isEqualTo("buy****");
        assertThat(AccountRecoveryService.maskLoginId("seller.account")).isEqualTo("seller.*******");
    }
}
