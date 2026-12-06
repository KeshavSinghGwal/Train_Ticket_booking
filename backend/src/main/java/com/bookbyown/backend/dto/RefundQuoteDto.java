package com.bookbyown.backend.dto;

import java.math.BigDecimal;

public record RefundQuoteDto(
        BigDecimal bookingAmount,
        BigDecimal estimatedRefund,
        BigDecimal fee,
        BigDecimal refundPercent,
        int hoursBeforeDeparture,
        String ruleDescription
) {}
