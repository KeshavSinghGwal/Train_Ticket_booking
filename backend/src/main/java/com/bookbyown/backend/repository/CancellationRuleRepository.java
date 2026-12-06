package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.CancellationRule;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CancellationRuleRepository extends JpaRepository<CancellationRule, Long> {
    List<CancellationRule> findAllByOrderByHoursBeforeDepartureDesc();
    Optional<CancellationRule> findFirstByHoursBeforeDepartureLessThanEqualOrderByHoursBeforeDepartureDesc(int hours);
}
