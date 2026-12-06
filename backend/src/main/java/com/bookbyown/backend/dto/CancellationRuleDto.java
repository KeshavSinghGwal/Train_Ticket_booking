package com.bookbyown.backend.dto;

import java.math.BigDecimal;

public record CancellationRuleDto(Long id, int hoursBeforeDeparture, BigDecimal refundPercent, BigDecimal flatFee) {}
