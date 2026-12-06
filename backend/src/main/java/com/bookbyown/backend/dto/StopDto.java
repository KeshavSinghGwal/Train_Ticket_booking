package com.bookbyown.backend.dto;

import java.time.LocalTime;

public record StopDto(
        int stopNumber,
        String stationCode,
        String stationName,
        LocalTime arrival,
        LocalTime departure,
        int distanceKm,
        int haltMinutes
) {}
