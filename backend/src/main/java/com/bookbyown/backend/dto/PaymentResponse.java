package com.bookbyown.backend.dto;

import java.math.BigDecimal;

public record PaymentResponse(
        Long id,
        Long bookingId,
        String orderId,
        String paymentId,
        BigDecimal amount,
        String status,
        String failureReason
) {}
