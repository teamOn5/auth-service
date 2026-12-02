package com.teamon5.auth.adaptor.out.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthOutboxJpaRepository extends JpaRepository<AuthOutboxEntity, Long> {

    List<AuthOutboxEntity> findByPublishedFalseOrderByCreatedAtAsc();

    Optional<AuthOutboxEntity> findByEventId(String eventId);
}
