package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.OtpPurpose;
import com.teamon5.auth.domain.model.SignUpEmailVerification;
import java.time.Instant;
import java.util.Optional;

public interface SignUpVerificationStore {

    void save(SignUpEmailVerification verification);

    Optional<SignUpEmailVerification> findLatest(String email, OtpPurpose purpose);

    Optional<SignUpEmailVerification> findLatestPending(String email, OtpPurpose purpose);

    Optional<SignUpEmailVerification> findByTokenHash(String tokenHash);

    void cancelPending(String email, OtpPurpose purpose, Instant cancelledAt);

    void cancel(String id, Instant cancelledAt);

    int recordFailure(String id);

    void markVerified(String id, String tokenHash, Instant tokenExpiresAt, Instant verifiedAt);

    /** VERIFIED 일 때만 CONSUMED 로 바꾼다. 바뀌었으면 true. 같은 토큰으로 두 번 가입하는 경쟁을 막는다. */
    boolean consume(String id, Instant consumedAt);

    /** 가입이 실패하면 토큰을 다시 쓸 수 있게 VERIFIED 로 되돌린다. */
    void release(String id);
}
