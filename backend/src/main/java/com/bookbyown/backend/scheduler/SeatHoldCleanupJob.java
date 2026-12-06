package com.bookbyown.backend.scheduler;

import com.bookbyown.backend.entity.Booking;
import com.bookbyown.backend.entity.BookingStatus;
import com.bookbyown.backend.entity.ReservationStatus;
import com.bookbyown.backend.entity.SeatReservation;
import com.bookbyown.backend.repository.BookingRepository;
import com.bookbyown.backend.repository.SeatReservationRepository;
import com.bookbyown.backend.service.WaitlistService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

/** Releases expired holds so a payment failure or abandoned checkout never blocks a seat forever. */
@Component
public class SeatHoldCleanupJob {
    private static final Logger log = LoggerFactory.getLogger(SeatHoldCleanupJob.class);
    private final SeatReservationRepository reservations;
    private final BookingRepository bookings;
    private final WaitlistService waitlistService;

    public SeatHoldCleanupJob(SeatReservationRepository reservations, BookingRepository bookings,
                              WaitlistService waitlistService) {
        this.reservations = reservations;
        this.bookings = bookings;
        this.waitlistService = waitlistService;
    }

    @Scheduled(fixedDelayString = "${app.seat-hold-sweep-ms:30000}")
    @Transactional
    public void releaseExpiredHolds() {
        List<SeatReservation> expired = reservations.findByStatusAndExpiresAtBefore(
                ReservationStatus.HOLD, Instant.now());
        for (SeatReservation reservation : expired) {
            reservation.setStatus(ReservationStatus.RELEASED);
            reservation.setExpiresAt(null);
            reservations.save(reservation);
            Booking booking = reservation.getBooking();
            if (booking != null && booking.getStatus() == BookingStatus.PENDING) {
                booking.setStatus(BookingStatus.CANCELLED);
                booking.setCancelledAt(Instant.now());
                bookings.save(booking);
                log.info("Released expired hold for booking {}", booking.getPnr());
                waitlistService.promoteFor(reservation.getSeat().getCoach().getTrain().getId(),
                        reservation.getJourneyDate(), reservation.getSeat().getCoach().getClassCode());
            }
        }
    }
}
