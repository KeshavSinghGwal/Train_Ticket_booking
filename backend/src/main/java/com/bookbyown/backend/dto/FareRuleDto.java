package com.bookbyown.backend.dto;

import java.math.BigDecimal;

public record FareRuleDto(
        Long id,
        Long trainId,
        String trainNumber,
        String classCode,
        BigDecimal baseFarePerKm,
        BigDecimal taxPercent,
        BigDecimal serviceFee
) {}
