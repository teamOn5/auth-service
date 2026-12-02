package com.teamon5.auth.adaptor.out.persistence;

import com.teamon5.auth.domain.model.OtpChallengeStatus;
import com.teamon5.auth.domain.model.OtpPurpose;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OtpChallengeJpaRepository extends JpaRepository<OtpChallengeEntity, String> {

    Optional<OtpChallengeEntity> findFirstByAccountUuidAndEmailAndPurposeAndStatusOrderByCreatedAtDesc(
            String accountUuid,
            String email,
            OtpPurpose purpose,
            OtpChallengeStatus status
    );

    List<OtpChallengeEntity> findByAccountUuidAndPurposeAndStatus(
            String accountUuid,
            OtpPurpose purpose,
            OtpChallengeStatus status
    );
}
