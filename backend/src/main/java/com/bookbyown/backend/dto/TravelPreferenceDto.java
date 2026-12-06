package com.bookbyown.backend.dto;

import jakarta.validation.constraints.Pattern;

public record TravelPreferenceDto(
        @Pattern(regexp = "^$|SL|3A|2A") String preferredClass,
        @Pattern(regexp = "^$|WINDOW|AISLE|NO_PREFERENCE") String seatPreference,
        Long favouriteStationId
) {}
