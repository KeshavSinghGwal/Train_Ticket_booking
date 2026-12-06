package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findByBookingId(Long bookingId);
    List<Refund> findByPaymentId(Long paymentId);
}
