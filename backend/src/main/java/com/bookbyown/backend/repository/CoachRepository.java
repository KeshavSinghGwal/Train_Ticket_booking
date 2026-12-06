package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.Coach;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CoachRepository extends JpaRepository<Coach, Long> {
    List<Coach> findByTrainIdAndClassCodeOrderByCoachNumberAsc(Long trainId, String classCode);
    List<Coach> findByTrainIdOrderByClassCodeAscCoachNumberAsc(Long trainId);
    Optional<Coach> findByTrainIdAndCoachNumber(Long trainId, String coachNumber);
}
