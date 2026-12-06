package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.Seat;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SeatRepository extends JpaRepository<Seat, Long> {
    List<Seat> findByCoachIdOrderBySeatNumberAsc(Long coachId);
    List<Seat> findAllByCoachIdIn(List<Long> coachIds);
}
