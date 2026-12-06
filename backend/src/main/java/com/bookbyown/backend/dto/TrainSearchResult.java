package com.bookbyown.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record TrainSearchResult(
        Long trainId,
        String trainNumber,
        String trainName,
        String fromCode,
        String toCode,
        LocalTime departure,
        LocalTime arrival,
        long durationMinutes,
        int distanceKm,
        List<AvailableClassDto> classes,
        BigDecimal minFare,
        String scheduleStatus,
        int delayMinutes
) {}
