package com.bookbyown.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalTime;

public record StopUpsertRequest(
        @NotBlank String stationCode,
        @NotNull Integer stopNumber,
        LocalTime arrival,
        @NotNull LocalTime departure,
        Integer distanceKm,
        Integer haltMinutes
) {}
