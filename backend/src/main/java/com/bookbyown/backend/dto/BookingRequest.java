package com.bookbyown.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.List;

public record BookingRequest(
        @NotNull Long trainId,
        @NotNull LocalDate journeyDate,
        @NotBlank String fromStationCode,
        @NotBlank String toStationCode,
        @NotBlank @Pattern(regexp = "SL|3A|2A") String classCode,
        @Valid @NotEmpty @Size(max = 6) List<PassengerRequest> passengers,
        @Pattern(regexp = "^$|WINDOW|AISLE|NO_PREFERENCE") String seatPreference,
        boolean adjacentSeats,
        String coachNumber,
        String idempotencyKey
) {}
