package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.OtpCode;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface OtpCodeRepository extends JpaRepository<OtpCode, Long> {
    Optional<OtpCode> findTopByDestinationAndPurposeAndConsumedFalseOrderByCreatedAtDesc(String destination, String purpose);
}
