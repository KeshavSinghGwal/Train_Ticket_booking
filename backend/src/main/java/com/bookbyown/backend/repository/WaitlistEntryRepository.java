package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.WaitlistEntry;
import com.bookbyown.backend.entity.WaitlistStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface WaitlistEntryRepository extends JpaRepository<WaitlistEntry, Long> {
    Optional<WaitlistEntry> findTopByTrainIdAndJourneyDateAndClassCodeAndStatusOrderByQueuePositionAsc(
            Long trainId, LocalDate date, String classCode, WaitlistStatus status);

    List<WaitlistEntry> findByTrainIdAndJourneyDateAndClassCodeAndStatusOrderByQueuePositionAsc(
            Long trainId, LocalDate date, String classCode, WaitlistStatus status);

    long countByTrainIdAndJourneyDateAndClassCodeAndStatus(
            Long trainId, LocalDate date, String classCode, WaitlistStatus status);

    List<WaitlistEntry> findByBookingId(Long bookingId);
}
