package com.teamon5.auth.adaptor.out.persistence;

import com.teamon5.auth.domain.model.SessionStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthSessionJpaRepository extends JpaRepository<AuthSessionEntity, String> {

    Optional<AuthSessionEntity> findByAccessTokenId(String accessTokenId);

    List<AuthSessionEntity> findByAccountUuidAndStatus(String accountUuid, SessionStatus status);
}
