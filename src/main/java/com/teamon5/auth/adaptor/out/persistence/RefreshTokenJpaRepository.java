package com.teamon5.auth.adaptor.out.persistence;

import com.teamon5.auth.domain.model.TokenStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenJpaRepository extends JpaRepository<RefreshTokenEntity, String> {

    Optional<RefreshTokenEntity> findByTokenHash(String tokenHash);

    List<RefreshTokenEntity> findBySessionIdAndStatus(String sessionId, TokenStatus status);
}
