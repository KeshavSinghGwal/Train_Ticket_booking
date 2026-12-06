package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.Payment;
import com.bookbyown.backend.entity.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByBookingId(Long bookingId);
    Optional<Payment> findByIdempotencyKey(String key);
    Optional<Payment> findByRazorpayOrderId(String orderId);
    Optional<Payment> findByRazorpayPaymentId(String paymentId);
    List<Payment> findByStatus(PaymentStatus status);
    long countByStatus(PaymentStatus status);
}
