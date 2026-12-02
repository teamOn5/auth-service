package com.teamon5.auth.adaptor.out.persistence;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthSessionJpaRepository extends JpaRepository<AuthSessionEntity, String> {

    Optional<AuthSessionEntity> findByAccessTokenId(String accessTokenId);
}
