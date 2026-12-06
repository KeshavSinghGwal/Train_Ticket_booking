package com.bookbyown.backend.dto;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CancellationRuleRequest(
        @NotNull Integer hoursBeforeDeparture,
        @NotNull BigDecimal refundPercent,
        BigDecimal flatFee
) {}
