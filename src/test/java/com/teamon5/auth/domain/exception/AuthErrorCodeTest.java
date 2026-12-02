package com.teamon5.auth.domain.exception;

import static org.assertj.core.api.Assertions.assertThatCode;

import com.msa.common.core.error.ErrorCodeValidator;
import org.junit.jupiter.api.Test;

class AuthErrorCodeTest {

    @Test
    void 코드는_AUTH_접두와_공통_형식을_지킨다() {
        assertThatCode(() -> ErrorCodeValidator.validate(AuthErrorCode.values())).doesNotThrowAnyException();
    }
}
