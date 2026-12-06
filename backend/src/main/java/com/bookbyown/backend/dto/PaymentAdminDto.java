package com.bookbyown.backend.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PaymentAdminDto(
        Long id,
        String pnr,
        String orderId,
        String paymentId,
        BigDecimal amount,
        String status,
        String failureReason,
        Instant createdAt
) {}
