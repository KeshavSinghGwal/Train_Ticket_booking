package com.bookbyown.backend.dto;

import java.time.LocalDate;
import java.util.List;

public record DisruptionResponse(
        Long id,
        Long trainId,
        String trainNumber,
        LocalDate journeyDate,
        String type,
        int delayMinutes,
        String reason,
        int affectedBookings,
        List<AlternativeJourney> alternatives
) {}
