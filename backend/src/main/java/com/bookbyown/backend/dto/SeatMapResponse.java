package com.bookbyown.backend.dto;

import java.time.LocalDate;
import java.util.List;

public record SeatMapResponse(
        Long trainId,
        String trainNumber,
        LocalDate journeyDate,
        String fromCode,
        String toCode,
        String classCode,
        List<CoachSeatMapDto> coaches,
        int availableSeats
) {}
