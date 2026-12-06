package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.FrequentPassenger;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FrequentPassengerRepository extends JpaRepository<FrequentPassenger, Long> {
    List<FrequentPassenger> findByUserIdOrderByIdDesc(Long userId);
}
