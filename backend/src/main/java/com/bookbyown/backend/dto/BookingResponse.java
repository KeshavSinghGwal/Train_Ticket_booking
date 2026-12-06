package com.bookbyown.backend.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record BookingResponse(
        Long id,
        String pnr,
        String status,
        String trainNumber,
        String trainName,
        LocalDate journeyDate,
        String fromCode,
        String toCode,
        String classCode,
        List<BookingPassengerDto> passengers,
        FareBreakdownDto fare,
        String paymentStatus,
        String disclaimer,
        Instant createdAt
) {}
