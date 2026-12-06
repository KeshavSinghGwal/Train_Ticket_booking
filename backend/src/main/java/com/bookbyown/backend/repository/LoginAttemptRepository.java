package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.LoginAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Long> {
    long countByIdentityKeyAndAttemptedAtAfter(String identityKey, Instant since);
    void deleteByAttemptedAtBefore(Instant cutoff);
}
