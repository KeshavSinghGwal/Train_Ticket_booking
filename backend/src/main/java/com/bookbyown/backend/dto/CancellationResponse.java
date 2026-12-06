package com.bookbyown.backend.dto;

import java.math.BigDecimal;

public record CancellationResponse(
        Long bookingId,
        String pnr,
        String status,
        BigDecimal estimatedRefund,
        Long refundId,
        String refundStatus,
        String message
) {}
