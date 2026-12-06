package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.ServiceDisruption;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;

public interface ServiceDisruptionRepository extends JpaRepository<ServiceDisruption, Long> {
    List<ServiceDisruption> findByTrainIdAndJourneyDateOrderByCreatedAtDesc(Long trainId, LocalDate date);
    List<ServiceDisruption> findByResolvedAtIsNullOrderByCreatedAtDesc();
}
