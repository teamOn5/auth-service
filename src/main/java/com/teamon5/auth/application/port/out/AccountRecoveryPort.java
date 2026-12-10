package com.teamon5.auth.application.port.out;

import java.time.Instant;
import java.util.Optional;

/** 아이디 찾기와 비밀번호 재설정·변경에 쓰는 계정 저장소 기능. */
public interface AccountRecoveryPort {

    /** 사용 중(ACTIVE)인 계정 중 이 이메일을 쓰는 계정. 대소문자는 구분하지 않는다. */
    Optional<RecoverableAccount> findActiveByEmail(String email);

    /** 사용 중인 계정의 비밀번호가 맞는지. */
    boolean passwordMatches(String accountUuid, String rawPassword);

    /** 사용 중인 계정의 비밀번호를 바꾼다. 계정이 없거나 사용 중이 아니면 ACCOUNT_NOT_FOUND. */
    void changePassword(String accountUuid, String rawPassword);

    record RecoverableAccount(String accountUuid, String loginId, Instant createdAt) {
    }
}
