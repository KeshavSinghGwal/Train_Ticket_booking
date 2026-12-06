package com.bookbyown.backend.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record RefundAdminDto(
        Long id,
        String pnr,
        BigDecimal amount,
        String status,
        String razorpayRefundId,
        String reason,
        Instant createdAt
) {}
