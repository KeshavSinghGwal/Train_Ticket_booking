package com.bookbyown.backend.service;

import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.*;
import com.bookbyown.backend.security.CurrentUser;
import com.bookbyown.backend.security.UserPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class BookingService {
    private static final String DISCLAIMER =
            "DEMONSTRATION ONLY: PNR, seats and QR ticket are simulated and not valid for actual railway travel.";
    private static final String PNR_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final SecureRandom random = new SecureRandom();

    private final BookingRepository bookings;
    private final PaymentRepository payments;
    private final TrainService trainService;
    private final StationService stationService;
    private final FareService fareService;
    private final SeatAllocationService seatAllocation;
    private final com.bookbyown.backend.config.AppProperties appProperties;

    public BookingService(BookingRepository bookings, PaymentRepository payments, TrainService trainService,
                          StationService stationService, FareService fareService,
                          SeatAllocationService seatAllocation,
                          com.bookbyown.backend.config.AppProperties appProperties) {
        this.bookings = bookings;
        this.payments = payments;
        this.trainService = trainService;
        this.stationService = stationService;
        this.fareService = fareService;
        this.seatAllocation = seatAllocation;
        this.appProperties = appProperties;
    }

    @Transactional
    public BookingResponse create(BookingRequest request) {
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            var existing = bookings.findByIdempotencyKey(request.idempotencyKey());
            if (existing.isPresent()) return toResponse(existing.get());
        }
        if (request.journeyDate().isBefore(LocalDate.now()))
            throw ApiException.badRequest("Journey date cannot be in the past");

        Train train = trainService.findById(request.trainId());
        StopDto fromStop = trainService.stopDto(train.getId(), request.fromStationCode());
        StopDto toStop = trainService.stopDto(train.getId(), request.toStationCode());
        if (fromStop.stopNumber() >= toStop.stopNumber())
            throw ApiException.badRequest("Source station must occur before destination on this train");

        var schedule = trainService.scheduleStatus(train.getId(), request.journeyDate());
        if ("CANCELLED".equals(schedule.status()))
            throw ApiException.conflict("This train is cancelled on the selected date");

        int count = request.passengers().size();
        FareBreakdownDto fare = fareService.calculateForDistance(train, fromStop.stopNumber(),
                toStop.stopNumber(), request.classCode(), count);

        String preference = request.seatPreference() == null ? "NO_PREFERENCE" : request.seatPreference();
        List<Seat> seats = seatAllocation.allocate(train.getId(), request.journeyDate(),
                fromStop.stopNumber(), toStop.stopNumber(), request.classCode(), count,
                preference, request.adjacentSeats(), request.coachNumber());

        User user = CurrentUser.get().getUser();
        Booking booking = new Booking();
        booking.setPnr(generatePnr());
        booking.setUser(user);
        booking.setTrain(train);
        booking.setFromStation(stationService.requireByCode(request.fromStationCode()));
        booking.setToStation(stationService.requireByCode(request.toStationCode()));
        booking.setJourneyDate(request.journeyDate());
        booking.setTravelClass(request.classCode());
        booking.setStatus(BookingStatus.PENDING);
        booking.setBaseAmount(fare.baseFare());
        booking.setTaxAmount(fare.tax());
        booking.setFeeAmount(fare.serviceFee());
        booking.setTotalAmount(fare.total());
        booking.setIdempotencyKey(blankToNull(request.idempotencyKey()));
        booking = bookings.save(booking);

        String holdReference = java.util.UUID.randomUUID().toString();
        Instant expiresAt = Instant.now().plusSeconds(appProperties.getSeatHoldMinutes() * 60L);
        seatAllocation.holdSeats(booking, seats, fromStop.stopNumber(), toStop.stopNumber(),
                booking.getFromStation(), booking.getToStation(), holdReference, expiresAt);

        for (int i = 0; i < count; i++) {
            PassengerRequest p = request.passengers().get(i);
            BookingPassenger passenger = new BookingPassenger();
            passenger.setBooking(booking);
            passenger.setName(p.name().trim());
            passenger.setAge(p.age());
            passenger.setGender(p.gender());
            passenger.setSeatPreference(p.seatPreference() == null || p.seatPreference().isBlank()
                    ? preference : p.seatPreference());
            Seat seat = seats.get(i);
            passenger.setSeat(seat);
            passenger.setSeatNumber(seat.getSeatNumber());
            passenger.setCoachNumber(seat.getCoach().getCoachNumber());
            passenger.setStatus(PassengerStatus.PENDING);
            booking.getPassengers().add(passenger);
        }
        bookings.save(booking);
        return toResponse(booking);
    }

    @Transactional(readOnly = true)
    public BookingResponse byId(Long id) {
        return toResponse(requireOwned(id));
    }

    @Transactional(readOnly = true)
    public BookingResponse byPnr(String pnr) {
        return toResponse(requireByPnr(pnr));
    }

    @Transactional(readOnly = true)
    public Booking requireByPnr(String pnr) {
        Booking booking = bookings.findByPnr(pnr.toUpperCase())
                .orElseThrow(() -> ApiException.notFound("Booking not found for PNR " + pnr));
        requireOwnership(booking);
        return booking;
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> myBookings(Pageable pageable) {
        Page<Booking> page = bookings.findByUserIdOrderByCreatedAtDesc(CurrentUser.id(), pageable);
        return PageResponse.of(page.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public PageResponse<BookingResponse> allBookings(Pageable pageable) {
        return PageResponse.of(bookings.findAllByOrderByCreatedAtDesc(pageable).map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public Booking requireOwned(Long id) {
        Booking booking = bookings.findById(id).orElseThrow(() -> ApiException.notFound("Booking not found"));
        requireOwnership(booking);
        return booking;
    }

    @Transactional(readOnly = true)
    public Booking requireById(Long id) {
        return bookings.findById(id).orElseThrow(() -> ApiException.notFound("Booking not found"));
    }

    private void requireOwnership(Booking booking) {
        UserPrincipal principal = CurrentUser.get();
        if (!booking.getUser().getId().equals(principal.getId()) && !principal.getUser().hasRole("ROLE_ADMIN"))
            throw ApiException.forbidden("This booking belongs to another account");
    }

    public BookingResponse toResponse(Booking booking) {
        List<BookingPassengerDto> passengerDtos = booking.getPassengers().stream()
                .sorted(Comparator.comparingLong(BookingPassenger::getId))
                .map(p -> new BookingPassengerDto(p.getId(), p.getName(), p.getAge(), p.getGender().name(),
                        p.getSeatPreference(), p.getCoachNumber(), p.getSeatNumber(), p.getStatus().name()))
                .collect(Collectors.toList());
        String paymentStatus = payments.findByBookingId(booking.getId()).stream()
                .max(Comparator.comparing(Payment::getCreatedAt))
                .map(p -> p.getStatus().name()).orElse("NONE");
        FareBreakdownDto fare = new FareBreakdownDto(booking.getBaseAmount(), booking.getTaxAmount(),
                booking.getFeeAmount(), booking.getTotalAmount(), "INR");
        return new BookingResponse(booking.getId(), booking.getPnr(), booking.getStatus().name(),
                booking.getTrain().getNumber(), booking.getTrain().getName(), booking.getJourneyDate(),
                booking.getFromStation().getCode(), booking.getToStation().getCode(), booking.getTravelClass(),
                passengerDtos, fare, paymentStatus, DISCLAIMER, booking.getCreatedAt());
    }

    private String generatePnr() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(10);
            for (int i = 0; i < 10; i++) sb.append(PNR_ALPHABET.charAt(random.nextInt(PNR_ALPHABET.length())));
            String pnr = sb.toString();
            if (bookings.findByPnr(pnr).isEmpty()) return pnr;
        }
        throw ApiException.conflict("Unable to generate a unique PNR");
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }
}
