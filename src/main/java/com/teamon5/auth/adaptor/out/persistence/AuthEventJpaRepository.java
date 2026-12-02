package com.teamon5.auth.adaptor.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AuthEventJpaRepository extends JpaRepository<AuthEventEntity, String> {
}
