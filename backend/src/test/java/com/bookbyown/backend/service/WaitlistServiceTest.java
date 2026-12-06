package com.bookbyown.backend.service;

import com.bookbyown.backend.TestFixtures;
import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.repository.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WaitlistServiceTest {
    @Test
    void promotesFirstEligibleEntryAndAssignsSeats() {
        WaitlistEntryRepository waitlist = mock(WaitlistEntryRepository.class);
        BookingRepository bookings = mock(BookingRepository.class);
        BookingPassengerRepository passengers = mock(BookingPassengerRepository.class);
        TrainService trainService = mock(TrainService.class);
        StationService stationService = mock(StationService.class);
        FareService fareService = mock(FareService.class);
        SeatAllocationService seatAllocation = mock(SeatAllocationService.class);
        NotificationService notifications = mock(NotificationService.class);
        BookingService bookingService = mock(BookingService.class);

        WaitlistService service = new WaitlistService(waitlist, bookings, passengers, trainService,
                stationService, fareService, seatAllocation, notifications, bookingService, new AppProperties());

        Train train = TestFixtures.train(1L, "12009");
        Booking booking = TestFixtures.booking(5L, train, TestFixtures.user(2L), "PNR1234567");
        booking.setStatus(BookingStatus.WAITLISTED);
        BookingPassenger passenger = new BookingPassenger();
        passenger.setId(1L);
        passenger.setBooking(booking);
        passenger.setStatus(PassengerStatus.WAITLISTED);
        booking.getPassengers().add(passenger);

        WaitlistEntry entry = new WaitlistEntry();
        entry.setId(1L);
        entry.setBooking(booking);
        entry.setUser(booking.getUser());
        entry.setTrain(train);
        entry.setJourneyDate(booking.getJourneyDate());
        entry.setFromStopNo(1);
        entry.setToStopNo(3);
        entry.setClassCode("3A");
        entry.setSeatPreference("WINDOW");
        entry.setQueuePosition(1);
        entry.setStatus(WaitlistStatus.ACTIVE);

        Coach coach = TestFixtures.coach(10L, train, "3A", "3A-1");
        Seat seat = TestFixtures.seat(11L, coach, "3", SeatType.WINDOW);
        when(waitlist.findByTrainIdAndJourneyDateAndClassCodeAndStatusOrderByQueuePositionAsc(
                1L, booking.getJourneyDate(), "3A", WaitlistStatus.ACTIVE)).thenReturn(List.of(entry));
        when(seatAllocation.allocate(1L, booking.getJourneyDate(), 1, 3, "3A", 1, "WINDOW", false, null))
                .thenReturn(List.of(seat));

        service.promoteFor(1L, booking.getJourneyDate(), "3A");

        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        assertEquals(WaitlistStatus.PROMOTED, entry.getStatus());
        assertEquals("3", passenger.getSeatNumber());
        assertEquals(PassengerStatus.CONFIRMED, passenger.getStatus());
        verify(seatAllocation).confirmSeats(booking);
        verify(notifications).notify(any(), eq("Waitlist promoted"), anyString(),
                eq("WAITLIST_UPDATE"), any());
    }

    @Test
    void leavesEntryActiveWhenNoSeatAvailable() {
        WaitlistEntryRepository waitlist = mock(WaitlistEntryRepository.class);
        SeatAllocationService seatAllocation = mock(SeatAllocationService.class);
        WaitlistService service = new WaitlistService(waitlist, mock(BookingRepository.class),
                mock(BookingPassengerRepository.class), mock(TrainService.class), mock(StationService.class),
                mock(FareService.class), seatAllocation, mock(NotificationService.class),
                mock(BookingService.class), new AppProperties());

        Booking booking = TestFixtures.booking(5L, TestFixtures.train(1L, "12009"),
                TestFixtures.user(2L), "PNR1234567");
        booking.setStatus(BookingStatus.WAITLISTED);
        BookingPassenger passenger = new BookingPassenger();
        passenger.setBooking(booking);
        passenger.setStatus(PassengerStatus.WAITLISTED);
        booking.getPassengers().add(passenger);
        WaitlistEntry entry = new WaitlistEntry();
        entry.setBooking(booking);
        entry.setTrain(TestFixtures.train(1L, "12009"));
        entry.setJourneyDate(LocalDate.now().plusDays(2));
        entry.setFromStopNo(1);
        entry.setToStopNo(3);
        entry.setClassCode("3A");
        entry.setSeatPreference("WINDOW");
        entry.setStatus(WaitlistStatus.ACTIVE);
        when(waitlist.findByTrainIdAndJourneyDateAndClassCodeAndStatusOrderByQueuePositionAsc(
                1L, entry.getJourneyDate(), "3A", WaitlistStatus.ACTIVE)).thenReturn(List.of(entry));
        when(seatAllocation.allocate(1L, entry.getJourneyDate(), 1, 3, "3A", 1,
                "WINDOW", false, null)).thenThrow(
                com.bookbyown.backend.exception.ApiException.conflict("no seats"));

        service.promoteFor(1L, entry.getJourneyDate(), "3A");

        assertEquals(WaitlistStatus.ACTIVE, entry.getStatus());
        verify(seatAllocation, never()).confirmSeats(any());
    }
}
