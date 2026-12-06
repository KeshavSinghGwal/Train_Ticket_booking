package com.bookbyown.backend.dto;

import java.math.BigDecimal;

public record AvailableClassDto(
        String classCode,
        int availableSeats,
        BigDecimal farePerPassenger,
        String coachPositionNote
) {}
