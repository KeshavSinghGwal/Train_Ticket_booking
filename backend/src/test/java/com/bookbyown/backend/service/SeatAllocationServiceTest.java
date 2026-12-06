package com.bookbyown.backend.service;

import com.bookbyown.backend.TestFixtures;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.CoachRepository;
import com.bookbyown.backend.repository.SeatRepository;
import com.bookbyown.backend.repository.SeatReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SeatAllocationServiceTest {
    private CoachRepository coaches;
    private SeatRepository seats;
    private SeatReservationRepository reservations;
    private SeatAllocationService service;
    private List<Seat> seatList;
    private Coach coach;

    @BeforeEach
    void setUp() {
        coaches = mock(CoachRepository.class);
        seats = mock(SeatRepository.class);
        reservations = mock(SeatReservationRepository.class);
        service = new SeatAllocationService(coaches, seats, reservations);

        Train train = TestFixtures.train(1L, "12009");
        coach = TestFixtures.coach(10L, train, "SL", "SL-1");
        seatList = List.of(
                TestFixtures.seat(1L, coach, "1", SeatType.WINDOW),
                TestFixtures.seat(2L, coach, "2", SeatType.AISLE),
                TestFixtures.seat(3L, coach, "3", SeatType.AISLE),
                TestFixtures.seat(4L, coach, "4", SeatType.WINDOW),
                TestFixtures.seat(5L, coach, "5", SeatType.WINDOW),
                TestFixtures.seat(6L, coach, "6", SeatType.AISLE));

        when(coaches.findByTrainIdAndClassCodeOrderByCoachNumberAsc(1L, "SL")).thenReturn(List.of(coach));
        when(seats.findAllByCoachIdIn(List.of(10L))).thenReturn(seatList);
        when(reservations.findOverlapping(any(LocalDate.class), anyCollection(), anyCollection(), anyInt(), anyInt()))
                .thenReturn(List.of());
    }

    @Test
    void allocatesAdjacentGroupOfSeats() {
        List<Seat> chosen = service.allocate(1L, LocalDate.now(), 1, 3, "SL", 3, "NO_PREFERENCE", true, null);
        assertEquals(List.of("1", "2", "3"), chosen.stream().map(Seat::getSeatNumber).toList());
    }

    @Test
    void respectsWindowPreferenceWithinAdjacentRun() {
        List<Seat> chosen = service.allocate(1L, LocalDate.now(), 1, 3, "SL", 2, "WINDOW", true, null);
        assertEquals("1", chosen.get(0).getSeatNumber());
        assertEquals(SeatType.WINDOW, chosen.get(0).getSeatType());
    }

    @Test
    void excludesOccupiedSeatsFromSegment() {
        SeatReservation occupied = new SeatReservation();
        occupied.setSeat(seatList.get(1));
        when(reservations.findOverlapping(any(LocalDate.class), anyCollection(), anyCollection(), anyInt(), anyInt()))
                .thenReturn(List.of(occupied));

        List<Seat> chosen = service.allocate(1L, LocalDate.now(), 1, 3, "SL", 2, "NO_PREFERENCE", false, null);
        assertFalse(chosen.contains(seatList.get(1)));
        assertEquals(2, chosen.size());
    }

    @Test
    void rejectsGroupWhenAdjacentSeatsUnavailable() {
        SeatReservation occupied1 = new SeatReservation();
        occupied1.setSeat(seatList.get(1));
        SeatReservation occupied2 = new SeatReservation();
        occupied2.setSeat(seatList.get(3));
        when(reservations.findOverlapping(any(LocalDate.class), anyCollection(), anyCollection(), anyInt(), anyInt()))
                .thenReturn(List.of(occupied1, occupied2));

        ApiException ex = assertThrows(ApiException.class,
                () -> service.allocate(1L, LocalDate.now(), 1, 3, "SL", 3, "NO_PREFERENCE", true, null));
        assertTrue(ex.getMessage().contains("Adjacent seats"));
    }

    @Test
    void rejectsWhenNotEnoughSeats() {
        ApiException ex = assertThrows(ApiException.class,
                () -> service.allocate(1L, LocalDate.now(), 1, 3, "SL", 7, "NO_PREFERENCE", false, null));
        assertTrue(ex.getMessage().contains("Only 6 seat"));
    }

    @Test
    void confirmsHoldUnderLockAndRejectsExpiredHold() {
        Booking booking = TestFixtures.booking(5L, coach.getTrain(), TestFixtures.user(2L), "PNR123");
        SeatReservation hold = new SeatReservation();
        hold.setId(1L);
        hold.setBooking(booking);
        hold.setSeat(seatList.get(0));
        hold.setStatus(ReservationStatus.HOLD);
        hold.setJourneyDate(booking.getJourneyDate());
        hold.setBoardingStopNo(1);
        hold.setDeboardingStopNo(3);
        hold.setExpiresAt(Instant.now().plusSeconds(600));
        when(reservations.findByBookingId(5L)).thenReturn(List.of(hold));
        when(reservations.findOverlappingForUpdate(any(), anyCollection(), anyCollection(), anyInt(), anyInt()))
                .thenReturn(List.of());

        service.confirmSeats(booking);

        assertEquals(ReservationStatus.CONFIRMED, hold.getStatus());
        assertNull(hold.getExpiresAt());
        verify(reservations).lockSeats(List.of(1L));

        hold.setStatus(ReservationStatus.HOLD);
        hold.setExpiresAt(Instant.now().minusSeconds(1));
        assertThrows(ApiException.class, () -> service.confirmSeats(booking));
    }
}
