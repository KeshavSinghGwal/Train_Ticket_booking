package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.PaymentEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentEventRepository extends JpaRepository<PaymentEvent, Long> {
    boolean existsByEventIdAndEventType(String eventId, String eventType);
}
