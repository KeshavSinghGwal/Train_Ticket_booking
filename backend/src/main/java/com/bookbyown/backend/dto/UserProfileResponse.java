package com.bookbyown.backend.dto;

import java.util.List;

public record UserProfileResponse(
        Long id,
        String fullName,
        String email,
        String mobile,
        boolean verified,
        List<String> roles,
        TravelPreferenceDto preferences,
        List<SavedRouteDto> savedRoutes,
        List<FrequentPassengerDto> frequentPassengers
) {}
