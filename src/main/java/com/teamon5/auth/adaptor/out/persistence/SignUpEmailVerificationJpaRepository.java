package com.teamon5.auth.adaptor.out.persistence;

import com.teamon5.auth.domain.model.OtpPurpose;
import com.teamon5.auth.domain.model.SignUpEmailVerificationStatus;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SignUpEmailVerificationJpaRepository extends JpaRepository<SignUpEmailVerificationEntity, String> {

    Optional<SignUpEmailVerificationEntity> findFirstByEmailAndPurposeOrderByCreatedAtDesc(
            String email, OtpPurpose purpose
    );

    Optional<SignUpEmailVerificationEntity> findFirstByEmailAndPurposeAndStatusOrderByCreatedAtDesc(
            String email, OtpPurpose purpose, SignUpEmailVerificationStatus status
    );

    Optional<SignUpEmailVerificationEntity> findByTokenHash(String tokenHash);

    List<SignUpEmailVerificationEntity> findByEmailAndPurposeAndStatus(
            String email, OtpPurpose purpose, SignUpEmailVerificationStatus status
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update SignUpEmailVerificationEntity v
               set v.status = :next, v.consumedAt = :consumedAt
             where v.id = :id and v.status = :expected
            """)
    int changeStatus(
            @Param("id") String id,
            @Param("expected") SignUpEmailVerificationStatus expected,
            @Param("next") SignUpEmailVerificationStatus next,
            @Param("consumedAt") Instant consumedAt
    );
}
