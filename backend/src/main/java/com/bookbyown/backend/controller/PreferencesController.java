package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.service.PreferencesService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Preferences and journey companion")
public class PreferencesController {
    private final PreferencesService service;

    public PreferencesController(PreferencesService service) { this.service = service; }

    @PutMapping("/api/preferences")
    public UserProfileResponse savePreferences(@Valid @RequestBody TravelPreferenceDto request) {
        return service.savePreferences(request);
    }

    @PostMapping("/api/preferences/routes")
    public UserProfileResponse saveRoute(@Valid @RequestBody SavedRouteDto request) {
        return service.saveRoute(request);
    }

    @DeleteMapping("/api/preferences/routes/{id}")
    public UserProfileResponse deleteRoute(@PathVariable Long id) { return service.deleteRoute(id); }

    @PostMapping("/api/preferences/passengers")
    public UserProfileResponse addPassenger(@Valid @RequestBody FrequentPassengerDto request) {
        return service.addFrequentPassenger(request);
    }

    @DeleteMapping("/api/preferences/passengers/{id}")
    public UserProfileResponse deletePassenger(@PathVariable Long id) {
        return service.deleteFrequentPassenger(id);
    }

    @GetMapping("/api/journeys/{bookingId}/companion")
    public JourneyCompanionDto companion(@PathVariable Long bookingId) { return service.companion(bookingId); }
}
