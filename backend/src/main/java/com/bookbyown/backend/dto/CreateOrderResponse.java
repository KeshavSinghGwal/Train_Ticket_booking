package com.bookbyown.backend.dto;

import java.math.BigDecimal;

public record CreateOrderResponse(
        String orderId,
        BigDecimal amount,
        String currency,
        String keyId,
        Long bookingId,
        boolean demoMode,
        String note
) {}
