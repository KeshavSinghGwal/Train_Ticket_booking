package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.TrainStop;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TrainStopRepository extends JpaRepository<TrainStop, Long> {
    List<TrainStop> findByTrainIdOrderByStopNumberAsc(Long trainId);
    Optional<TrainStop> findByTrainIdAndStopNumber(Long trainId, int stopNumber);
    Optional<TrainStop> findByTrainIdAndStationId(Long trainId, Long stationId);
}
