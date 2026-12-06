package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByJtiHash(String jtiHash);
    List<RefreshToken> findByUserIdAndRevokedFalseAndExpiresAtAfter(Long userId, Instant now);
    void deleteByExpiresAtBefore(Instant cutoff);
}
