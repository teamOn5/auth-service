package com.teamon5.auth.application.port.out;

import com.teamon5.auth.domain.model.OtpChallenge;
import com.teamon5.auth.domain.model.OtpPurpose;
import java.time.Instant;
import java.util.Optional;

public interface OtpChallengeStore {

    void save(OtpChallenge challenge);

    Optional<OtpChallenge> findChallenge(String challengeId);

    Optional<OtpChallenge> findPending(String accountUuid, String email, OtpPurpose purpose);

    void cancelPending(String accountUuid, OtpPurpose purpose, Instant cancelledAt);

    void cancel(String challengeId, Instant cancelledAt);

    void markVerified(String challengeId, Instant verifiedAt);
}
