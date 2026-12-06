package com.bookbyown.backend.dto;

public record SavedRouteDto(
        Long id,
        Long fromStationId,
        String fromCode,
        Long toStationId,
        String toCode,
        String classCode,
        String seatPreference
) {}
