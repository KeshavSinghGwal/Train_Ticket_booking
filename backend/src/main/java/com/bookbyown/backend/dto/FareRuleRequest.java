package com.bookbyown.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record FareRuleRequest(
        Long trainId,
        @NotBlank String classCode,
        @NotNull BigDecimal baseFarePerKm,
        BigDecimal taxPercent,
        BigDecimal serviceFee
) {}
