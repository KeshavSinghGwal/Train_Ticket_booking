package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.ScheduleStatus;
import com.bookbyown.backend.entity.TrainSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TrainScheduleRepository extends JpaRepository<TrainSchedule, Long> {
    Optional<TrainSchedule> findByTrainIdAndJourneyDate(Long trainId, LocalDate journeyDate);
    List<TrainSchedule> findByJourneyDateAndStatusNot(LocalDate date, ScheduleStatus status);
    List<TrainSchedule> findByTrainIdAndJourneyDateBetween(Long trainId, LocalDate from, LocalDate to);
}
