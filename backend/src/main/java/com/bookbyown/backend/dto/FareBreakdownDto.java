package com.bookbyown.backend.dto;

import java.math.BigDecimal;

public record FareBreakdownDto(
        BigDecimal baseFare,
        BigDecimal tax,
        BigDecimal serviceFee,
        BigDecimal total,
        String currency
) {}
