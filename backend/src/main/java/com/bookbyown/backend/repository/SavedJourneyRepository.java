package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.SavedJourney;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface SavedJourneyRepository extends JpaRepository<SavedJourney, Long> {
    List<SavedJourney> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<SavedJourney> findByUserIdAndFromStationIdAndToStationId(Long userId, Long fromId, Long toId);
}
