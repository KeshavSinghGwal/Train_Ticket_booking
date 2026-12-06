package com.bookbyown.backend.service;

import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.*;
import com.bookbyown.backend.security.CurrentUser;
import com.bookbyown.backend.util.BookingStateMachine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** FIFO waitlist with automatic promotion when seats are released. */
@Service
public class WaitlistService {
    private static final Logger log = LoggerFactory.getLogger(WaitlistService.class);
    private final WaitlistEntryRepository waitlist;
    private final BookingRepository bookings;
    private final BookingPassengerRepository passengerRepository;
    private final TrainService trainService;
    private final StationService stationService;
    private final FareService fareService;
    private final SeatAllocationService seatAllocation;
    private final NotificationService notifications;
    private final BookingService bookingService;
    private final AppProperties appProperties;

    public WaitlistService(WaitlistEntryRepository waitlist, BookingRepository bookings,
                           BookingPassengerRepository passengerRepository, TrainService trainService,
                           StationService stationService, FareService fareService,
                           SeatAllocationService seatAllocation, NotificationService notifications,
                           BookingService bookingService, AppProperties appProperties) {
        this.waitlist = waitlist;
        this.bookings = bookings;
        this.passengerRepository = passengerRepository;
        this.trainService = trainService;
        this.stationService = stationService;
        this.fareService = fareService;
        this.seatAllocation = seatAllocation;
        this.notifications = notifications;
        this.bookingService = bookingService;
        this.appProperties = appProperties;
    }

    @Transactional
    public BookingResponse join(BookingRequest request) {
        if (request.journeyDate().isBefore(LocalDate.now()))
            throw ApiException.badRequest("Journey date cannot be in the past");
        Train train = trainService.findById(request.trainId());
        StopDto from = trainService.stopDto(train.getId(), request.fromStationCode());
        StopDto to = trainService.stopDto(train.getId(), request.toStationCode());
        if (from.stopNumber() >= to.stopNumber())
            throw ApiException.badRequest("Invalid journey segment");

        int available = seatAllocation.availableCount(train.getId(), request.journeyDate(),
                from.stopNumber(), to.stopNumber(), request.classCode());
        if (available >= request.passengers().size())
            throw ApiException.conflict("Confirmed seats are available; use the normal booking flow");

        FareBreakdownDto fare = fareService.calculateForDistance(train, from.stopNumber(),
                to.stopNumber(), request.classCode(), request.passengers().size());
        Booking booking = new Booking();
        booking.setPnr(generatePnr());
        booking.setUser(CurrentUser.get().getUser());
        booking.setTrain(train);
        booking.setFromStation(stationService.requireByCode(request.fromStationCode()));
        booking.setToStation(stationService.requireByCode(request.toStationCode()));
        booking.setJourneyDate(request.journeyDate());
        booking.setTravelClass(request.classCode());
        booking.setStatus(BookingStatus.WAITLISTED);
        booking.setBaseAmount(fare.baseFare());
        booking.setTaxAmount(fare.tax());
        booking.setFeeAmount(fare.serviceFee());
        booking.setTotalAmount(fare.total());
        booking = bookings.save(booking);

        String preference = request.seatPreference() == null ? "NO_PREFERENCE" : request.seatPreference();
        for (PassengerRequest p : request.passengers()) {
            BookingPassenger passenger = new BookingPassenger();
            passenger.setBooking(booking);
            passenger.setName(p.name());
            passenger.setAge(p.age());
            passenger.setGender(p.gender());
            passenger.setSeatPreference(p.seatPreference() == null ? preference : p.seatPreference());
            passenger.setStatus(PassengerStatus.WAITLISTED);
            booking.getPassengers().add(passenger);
        }
        bookings.save(booking);

        WaitlistEntry entry = new WaitlistEntry();
        entry.setBooking(booking);
        entry.setUser(booking.getUser());
        entry.setTrain(train);
        entry.setJourneyDate(request.journeyDate());
        entry.setFromStopNo(from.stopNumber());
        entry.setToStopNo(to.stopNumber());
        entry.setClassCode(request.classCode());
        entry.setSeatPreference(preference);
        entry.setQueuePosition((int) waitlist.countByTrainIdAndJourneyDateAndClassCodeAndStatus(
                train.getId(), request.journeyDate(), request.classCode(), WaitlistStatus.ACTIVE) + 1);
        entry.setStatus(WaitlistStatus.ACTIVE);
        waitlist.save(entry);

        notifications.notify(booking.getUser(), "Added to waitlist",
                "You are position " + entry.getQueuePosition() + " on the waitlist for "
                        + train.getNumber() + " (" + booking.getPnr() + ")",
                "WAITLIST_UPDATE", Map.of("pnr", booking.getPnr(), "position", String.valueOf(entry.getQueuePosition())));
        return bookingService.toResponse(booking);
    }

    /** Promotes the next eligible entry; called after cancellation, hold expiry or seat release. */
    @Transactional
    public void promoteFor(Long trainId, LocalDate date, String classCode) {
        List<WaitlistEntry> queue = waitlist.findByTrainIdAndJourneyDateAndClassCodeAndStatusOrderByQueuePositionAsc(
                trainId, date, classCode, WaitlistStatus.ACTIVE);
        for (WaitlistEntry entry : queue) {
            Booking booking = entry.getBooking();
            int count = booking.getPassengers().size();
            try {
                List<Seat> seats = seatAllocation.allocate(trainId, date,
                        entry.getFromStopNo(), entry.getToStopNo(), entry.getClassCode(), count,
                        entry.getSeatPreference(), false, null);
                String holdRef = UUID.randomUUID().toString();
                seatAllocation.holdSeats(booking, seats, entry.getFromStopNo(), entry.getToStopNo(),
                        booking.getFromStation(), booking.getToStation(), holdRef,
                        Instant.now().plusSeconds(appProperties.getSeatHoldMinutes() * 60L));
                seatAllocation.confirmSeats(booking);

                BookingStateMachine.validate(booking.getStatus(), BookingStatus.CONFIRMED);
                booking.setStatus(BookingStatus.CONFIRMED);
                booking.setConfirmedAt(Instant.now());
                bookings.save(booking);
                List<BookingPassenger> passengers = booking.getPassengers().stream()
                        .sorted(Comparator.comparingLong(BookingPassenger::getId)).toList();
                for (int i = 0; i < passengers.size(); i++) {
                    passengers.get(i).setSeat(seats.get(i));
                    passengers.get(i).setSeatNumber(seats.get(i).getSeatNumber());
                    passengers.get(i).setCoachNumber(seats.get(i).getCoach().getCoachNumber());
                    passengers.get(i).setStatus(PassengerStatus.CONFIRMED);
                    passengerRepository.save(passengers.get(i));
                }
                entry.setStatus(WaitlistStatus.PROMOTED);
                entry.setPromotedAt(Instant.now());
                waitlist.save(entry);

                notifications.notify(booking.getUser(), "Waitlist promoted",
                        "Great news! Your waitlisted booking " + booking.getPnr() + " is now confirmed.",
                        "WAITLIST_UPDATE", Map.of("pnr", booking.getPnr()));
                log.info("Promoted waitlist entry {} for booking {}", entry.getId(), booking.getPnr());
                return;
            } catch (ApiException ex) {
                log.debug("Waitlist entry {} cannot be promoted yet: {}", entry.getId(), ex.getMessage());
            }
        }
    }

    @Transactional(readOnly = true)
    public WaitlistStatusResponse status(Long bookingId) {
        Booking booking = bookingService.requireOwned(bookingId);
        return waitlist.findByBookingId(bookingId).stream()
                .max(Comparator.comparingLong(WaitlistEntry::getId))
                .map(e -> new WaitlistStatusResponse(booking.getId(), booking.getPnr(), booking.getStatus().name(),
                        e.getId(), e.getQueuePosition(), e.getStatus().name(),
                        "Queue position is among active waitlist entries for this train, date and class."))
                .orElse(new WaitlistStatusResponse(booking.getId(), booking.getPnr(), booking.getStatus().name(),
                        null, 0, "NONE", "This booking is not on a waitlist."));
    }

    private String generatePnr() {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
        java.security.SecureRandom random = new java.security.SecureRandom();
        for (int i = 0; i < 20; i++) {
            StringBuilder sb = new StringBuilder(10);
            for (int j = 0; j < 10; j++) sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
            if (bookings.findByPnr(sb.toString()).isEmpty()) return sb.toString();
        }
        throw ApiException.conflict("Unable to generate a unique PNR");
    }
}
