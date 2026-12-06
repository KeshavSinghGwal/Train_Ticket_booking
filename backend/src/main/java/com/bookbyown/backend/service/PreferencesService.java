package com.bookbyown.backend.service;

import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.*;
import com.bookbyown.backend.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
public class PreferencesService {
    private final UserPreferenceRepository preferences;
    private final SavedJourneyRepository routes;
    private final FrequentPassengerRepository frequent;
    private final UserRepository users;
    private final StationRepository stations;
    private final BookingService bookingService;
    private final AuthService authService;
    private final TrainStopRepository stops;

    public PreferencesService(UserPreferenceRepository preferences, SavedJourneyRepository routes,
                              FrequentPassengerRepository frequent, UserRepository users,
                              StationRepository stations, BookingService bookingService,
                              AuthService authService, TrainStopRepository stops) {
        this.preferences = preferences;
        this.routes = routes;
        this.frequent = frequent;
        this.users = users;
        this.stations = stations;
        this.bookingService = bookingService;
        this.authService = authService;
        this.stops = stops;
    }

    @Transactional
    public UserProfileResponse savePreferences(TravelPreferenceDto request) {
        User user = CurrentUser.get().getUser();
        UserPreference p = preferences.findByUserId(user.getId()).orElseGet(() -> {
            UserPreference np = new UserPreference();
            np.setUser(user);
            return np;
        });
        p.setPreferredClass(request.preferredClass());
        p.setSeatPreference(request.seatPreference());
        p.setFavouriteStation(request.favouriteStationId() == null ? null
                : stations.getReferenceById(request.favouriteStationId()));
        p.setUpdatedAt(java.time.Instant.now());
        preferences.save(p);
        return authService.toProfile(user);
    }

    @Transactional
    public UserProfileResponse saveRoute(SavedRouteDto request) {
        User user = CurrentUser.get().getUser();
        var existing = routes.findByUserIdAndFromStationIdAndToStationId(
                user.getId(), request.fromStationId(), request.toStationId());
        SavedJourney journey = existing.orElseGet(SavedJourney::new);
        journey.setUser(user);
        journey.setFromStation(stations.getReferenceById(request.fromStationId()));
        journey.setToStation(stations.getReferenceById(request.toStationId()));
        journey.setClassCode(request.classCode());
        journey.setSeatPreference(request.seatPreference());
        journey.setFavourite(true);
        routes.save(journey);
        return authService.toProfile(user);
    }

    @Transactional
    public UserProfileResponse deleteRoute(Long id) {
        SavedJourney journey = routes.findById(id)
                .orElseThrow(() -> ApiException.notFound("Saved route not found"));
        if (!journey.getUser().getId().equals(CurrentUser.id())) throw ApiException.forbidden("Not your route");
        routes.delete(journey);
        return authService.toProfile(CurrentUser.get().getUser());
    }

    @Transactional
    public UserProfileResponse addFrequentPassenger(FrequentPassengerDto request) {
        User user = CurrentUser.get().getUser();
        FrequentPassenger p = new FrequentPassenger();
        p.setUser(user);
        p.setName(request.name());
        p.setAge(request.age());
        p.setGender(com.bookbyown.backend.entity.Gender.valueOf(request.gender().toUpperCase()));
        p.setSeatPreference(request.seatPreference());
        frequent.save(p);
        return authService.toProfile(user);
    }

    @Transactional
    public UserProfileResponse deleteFrequentPassenger(Long id) {
        FrequentPassenger p = frequent.findById(id)
                .orElseThrow(() -> ApiException.notFound("Passenger not found"));
        if (!p.getUser().getId().equals(CurrentUser.id())) throw ApiException.forbidden("Not your passenger");
        frequent.delete(p);
        return authService.toProfile(CurrentUser.get().getUser());
    }

    @Transactional(readOnly = true)
    public JourneyCompanionDto companion(Long bookingId) {
        Booking booking = bookingService.requireOwned(bookingId);
        BookingResponse response = bookingService.toResponse(booking);
        LocalTime time = stops.findByTrainIdAndStopNumber(booking.getTrain().getId(), 1)
                .map(s -> s.getDepartureTime()).orElse(LocalTime.of(6, 0));
        LocalDateTime departure = LocalDateTime.of(booking.getJourneyDate(), time);
        long minutes = Duration.between(LocalDateTime.now(), departure).toMinutes();
        List<String> checklist = List.of(
                "Carry a valid photo ID",
                "Arrive at the station at least 60 minutes before departure",
                "Download your QR ticket for offline viewing",
                "Check the demonstration coach position in your ticket",
                "Keep your PNR handy for enquiries");
        String coaches = booking.getPassengers().stream().map(BookingPassenger::getCoachNumber)
                .filter(java.util.Objects::nonNull).distinct().collect(java.util.stream.Collectors.joining(", "));
        String seats = booking.getPassengers().stream().map(BookingPassenger::getSeatNumber)
                .filter(java.util.Objects::nonNull).collect(java.util.stream.Collectors.joining(", "));
        return new JourneyCompanionDto(response, departure, minutes, checklist, coaches, seats,
                "Demonstration coach positions and timings are administrator-managed samples, NOT live railway data.",
                booking.getStatus() == BookingStatus.CONFIRMED);
    }
}
