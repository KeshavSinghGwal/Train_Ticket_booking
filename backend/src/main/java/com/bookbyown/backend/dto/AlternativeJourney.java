package com.bookbyown.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AlternativeJourney(
        String fromCode,
        String toCode,
        LocalDate journeyDate,
        List<AlternativeLeg> legs,
        long totalDurationMinutes,
        long transferWaitMinutes,
        BigDecimal estimatedFare,
        List<String> transferStations,
        String disclaimer
) {}
