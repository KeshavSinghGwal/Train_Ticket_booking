package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.FareRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface FareRuleRepository extends JpaRepository<FareRule, Long> {
    Optional<FareRule> findByClassCodeAndTrainIdIsNull(String classCode);
    Optional<FareRule> findByTrainIdAndClassCode(Long trainId, String classCode);
    List<FareRule> findAllByOrderByClassCodeAsc();
}
