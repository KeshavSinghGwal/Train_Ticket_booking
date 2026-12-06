package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.RevokedToken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;

public interface RevokedTokenRepository extends JpaRepository<RevokedToken, Long> {
    boolean existsByJtiHash(String jtiHash);
    void deleteByExpiresAtBefore(Instant cutoff);
}
