package com.bookbyown.backend.service;

import com.bookbyown.backend.dto.CoachSeatMapDto;
import com.bookbyown.backend.dto.SeatDto;
import com.bookbyown.backend.dto.SeatMapResponse;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Segment-aware seat allocation. A seat may be sold to different passengers on
 * non-overlapping journey portions. Holds are advisory; confirmation re-checks
 * overlap while holding a PESSIMISTIC_WRITE lock on the seat rows, and a
 * PostgreSQL exclusion constraint is the final database-level guarantee.
 */
@Service
public class SeatAllocationService {
    private final CoachRepository coaches;
    private final SeatRepository seats;
    private final SeatReservationRepository reservations;

    public SeatAllocationService(CoachRepository coaches, SeatRepository seats,
                                 SeatReservationRepository reservations) {
        this.coaches = coaches;
        this.seats = seats;
        this.reservations = reservations;
    }

    public List<Coach> coachesFor(Long trainId, String classCode) {
        return coaches.findByTrainIdAndClassCodeOrderByCoachNumberAsc(trainId, classCode);
    }

    public Set<Long> occupiedSeatIds(Long trainId, LocalDate date, int fromStop, int toStop, String classCode) {
        List<Long> seatIds = classSeats(trainId, classCode).stream().map(Seat::getId).collect(Collectors.toList());
        if (seatIds.isEmpty()) return Set.of();
        return reservations.findOverlapping(date,
                        List.of(ReservationStatus.HOLD, ReservationStatus.CONFIRMED), seatIds, fromStop, toStop)
                .stream().map(r -> r.getSeat().getId()).collect(Collectors.toSet());
    }

    public int availableCount(Long trainId, LocalDate date, int fromStop, int toStop, String classCode) {
        return classSeats(trainId, classCode).size() - occupiedSeatIds(trainId, date, fromStop, toStop, classCode).size();
    }

    public SeatMapResponse seatMap(Train train, LocalDate date, String fromCode, String toCode,
                                   int fromStop, int toStop, String classCode) {
        Set<Long> occupied = occupiedSeatIds(train.getId(), date, fromStop, toStop, classCode);

        List<CoachSeatMapDto> maps = new ArrayList<>();
        for (Coach coach : coachesFor(train.getId(), classCode)) {
            List<SeatDto> seatDtos = seats.findByCoachIdOrderBySeatNumberAsc(coach.getId()).stream()
                    .filter(Seat::isActive)
                    .map(s -> new SeatDto(s.getSeatNumber(), s.getSeatType().name(), occupied.contains(s.getId())))
                    .collect(Collectors.toList());
            maps.add(new CoachSeatMapDto(coach.getId(), coach.getCoachNumber(), coach.getClassCode(),
                    coach.getPositionNote(), seatDtos));
        }
        long free = maps.stream().flatMap(m -> m.seats().stream()).filter(s -> !s.occupied()).count();
        return new SeatMapResponse(train.getId(), train.getNumber(), date, fromCode, toCode, classCode,
                maps, (int) free);
    }

    /** Selects seats that satisfy the preference and group-seating request. */
    public List<Seat> allocate(Long trainId, LocalDate date, int fromStop, int toStop, String classCode,
                               int count, String preference, boolean adjacent, String coachNumber) {
        Set<Long> occupied = occupiedSeatIds(trainId, date, fromStop, toStop, classCode);
        List<Seat> pool = classSeats(trainId, classCode).stream()
                .filter(s -> !occupied.contains(s.getId()))
                .filter(s -> coachNumber == null || coachNumber.isBlank()
                        || s.getCoach().getCoachNumber().equalsIgnoreCase(coachNumber))
                .collect(Collectors.toList());
        if (pool.size() < count) {
            throw ApiException.conflict("Only " + pool.size() + " seat(s) available for " + count
                    + " passenger(s) on this segment");
        }

        if (adjacent || count > 1) {
            List<Seat> run = findAdjacentRun(pool, count);
            if (run != null) return preferenceRun(run, preference, count);
            if (adjacent && count > 1) {
                throw ApiException.conflict("Adjacent seats are not available; try a different class or journey");
            }
        }
        return pool.stream()
                .sorted(comparator(preference))
                .limit(count)
                .collect(Collectors.toList());
    }

    private List<Seat> preferenceRun(List<Seat> run, String preference, int count) {
        if ("WINDOW".equals(preference)) {
            for (int i = 0; i + count <= run.size(); i++) {
                if (run.get(i).getSeatType() == SeatType.WINDOW) return new ArrayList<>(run.subList(i, i + count));
            }
        }
        if ("AISLE".equals(preference)) {
            for (int i = 0; i + count <= run.size(); i++) {
                if (run.get(i).getSeatType() == SeatType.AISLE) return new ArrayList<>(run.subList(i, i + count));
            }
        }
        return new ArrayList<>(run.subList(0, count));
    }

    private Comparator<Seat> comparator(String preference) {
        Comparator<Seat> byPref = "WINDOW".equals(preference)
                ? Comparator.comparing((Seat s) -> s.getSeatType() != SeatType.WINDOW)
                : "AISLE".equals(preference)
                    ? Comparator.comparing((Seat s) -> s.getSeatType() != SeatType.AISLE)
                    : Comparator.comparing((Seat s) -> 0);
        return byPref
                .thenComparing(s -> s.getCoach().getCoachNumber())
                .thenComparingInt(s -> number(s.getSeatNumber()));
    }

    private List<Seat> findAdjacentRun(List<Seat> pool, int count) {
        Map<Long, List<Seat>> byCoach = pool.stream()
                .collect(Collectors.groupingBy(s -> s.getCoach().getId()));
        for (List<Seat> coachSeats : byCoach.values()) {
            List<Seat> sorted = coachSeats.stream()
                    .sorted(Comparator.comparingInt(s -> number(s.getSeatNumber())))
                    .collect(Collectors.toList());
            for (int i = 0; i + count <= sorted.size(); i++) {
                boolean consecutive = true;
                for (int j = 1; j < count; j++) {
                    if (number(sorted.get(i + j).getSeatNumber())
                            != number(sorted.get(i + j - 1).getSeatNumber()) + 1) {
                        consecutive = false;
                        break;
                    }
                }
                if (consecutive) return new ArrayList<>(sorted.subList(i, i + count));
            }
        }
        return null;
    }

    @Transactional
    public void holdSeats(Booking booking, List<Seat> chosen, int fromStop, int toStop,
                          Station from, Station to, String holdReference, Instant expiresAt) {
        for (Seat seat : chosen) {
            SeatReservation reservation = new SeatReservation();
            reservation.setSeat(seat);
            reservation.setBooking(booking);
            reservation.setJourneyDate(booking.getJourneyDate());
            reservation.setBoardingStopNo(fromStop);
            reservation.setDeboardingStopNo(toStop);
            reservation.setBoardingStation(from);
            reservation.setDeboardingStation(to);
            reservation.setStatus(ReservationStatus.HOLD);
            reservation.setHoldReference(holdReference);
            reservation.setExpiresAt(expiresAt);
            reservations.save(reservation);
        }
    }

    /** Locks seats, verifies the hold is still valid and that no confirmed overlap exists. */
    @Transactional
    public void confirmSeats(Booking booking) {
        List<SeatReservation> holds = reservations.findByBookingId(booking.getId()).stream()
                .filter(r -> r.getStatus() == ReservationStatus.HOLD)
                .sorted(Comparator.comparingLong(r -> r.getSeat().getId()))
                .collect(Collectors.toList());
        if (holds.isEmpty()) throw ApiException.conflict("No active seat hold found for this booking");

        List<Long> seatIds = holds.stream().map(r -> r.getSeat().getId()).distinct().sorted().toList();
        seats.findAllById(seatIds); // warm the persistence context
        reservations.lockSeats(seatIds);

        for (SeatReservation hold : holds) {
            if (hold.getExpiresAt() != null && hold.getExpiresAt().isBefore(Instant.now())) {
                throw ApiException.conflict("Seat hold expired. Please create a new booking.");
            }
            List<SeatReservation> conflicts = reservations.findOverlappingForUpdate(
                    booking.getJourneyDate(), List.of(ReservationStatus.CONFIRMED),
                    List.of(hold.getSeat().getId()), hold.getBoardingStopNo(), hold.getDeboardingStopNo())
                    .stream().filter(r -> !r.getBooking().getId().equals(booking.getId())).toList();
            if (!conflicts.isEmpty()) throw ApiException.conflict("A seat was already confirmed for this segment");
            hold.setStatus(ReservationStatus.CONFIRMED);
            hold.setExpiresAt(null);
            reservations.save(hold);
        }
    }

    @Transactional
    public void release(Booking booking, ReservationStatus fromStatus) {
        reservations.findByBookingId(booking.getId()).stream()
                .filter(r -> r.getStatus() == fromStatus)
                .forEach(r -> { r.setStatus(ReservationStatus.RELEASED); r.setExpiresAt(null); reservations.save(r); });
    }

    public List<SeatReservation> reservationsOf(Long bookingId) {
        return reservations.findByBookingId(bookingId);
    }

    private List<Seat> classSeats(Long trainId, String classCode) {
        List<Long> coachIds = coachesFor(trainId, classCode).stream().map(Coach::getId).collect(Collectors.toList());
        if (coachIds.isEmpty()) return List.of();
        return seats.findAllByCoachIdIn(coachIds).stream().filter(Seat::isActive).collect(Collectors.toList());
    }

    private int number(String value) {
        try { return Integer.parseInt(value.replaceAll("\\D", "")); }
        catch (NumberFormatException e) { return Integer.MAX_VALUE; }
    }
}
