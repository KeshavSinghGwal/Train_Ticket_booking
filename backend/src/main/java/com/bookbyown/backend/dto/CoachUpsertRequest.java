package com.bookbyown.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CoachUpsertRequest(
        @NotNull Long trainId,
        @NotBlank String classCode,
        @NotBlank String coachNumber,
        Integer seatRows,
        Integer seatsPerRow,
        String positionNote,
        boolean generateSeats
) {}
