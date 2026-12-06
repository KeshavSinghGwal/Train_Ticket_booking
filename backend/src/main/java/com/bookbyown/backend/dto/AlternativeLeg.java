package com.bookbyown.backend.dto;

import java.math.BigDecimal;
import java.time.LocalTime;

public record AlternativeLeg(
        String trainNumber,
        String trainName,
        String fromCode,
        String toCode,
        LocalTime departure,
        LocalTime arrival,
        int distanceKm,
        BigDecimal fare
) {}
