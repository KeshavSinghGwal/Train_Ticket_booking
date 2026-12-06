package com.bookbyown.backend.service;

import com.bookbyown.backend.TestFixtures;
import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.config.RazorpayProperties;
import com.bookbyown.backend.dto.RefundQuoteDto;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.integration.RazorpayGateway;
import com.bookbyown.backend.repository.*;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CancellationServiceTest {
    @Test
    void cancellingConfirmedBookingReleasesSeatsAndProcessesRefund() {
        BookingService bookingService = mock(BookingService.class);
        FareService fareService = mock(FareService.class);
        SeatAllocationService seatAllocation = mock(SeatAllocationService.class);
        NotificationService notifications = mock(NotificationService.class);
        PaymentRepository payments = mock(PaymentRepository.class);
        RefundRepository refunds = mock(RefundRepository.class);
        BookingRepository bookings = mock(BookingRepository.class);
        BookingPassengerRepository passengers = mock(BookingPassengerRepository.class);
        WaitlistService waitlist = mock(WaitlistService.class);
        RazorpayGateway gateway = mock(RazorpayGateway.class);
        RazorpayProperties razorpayProperties = mock(RazorpayProperties.class);
        AppProperties appProperties = new AppProperties();
        appProperties.setDemoMode(true);

        CancellationService service = new CancellationService(bookingService, fareService, seatAllocation,
                notifications, payments, refunds, bookings, passengers, waitlist, gateway,
                razorpayProperties, appProperties);

        Booking booking = TestFixtures.booking(5L, TestFixtures.train(1L, "12009"),
                TestFixtures.user(2L), "PNR1234567");
        Payment payment = new Payment();
        payment.setId(3L);
        payment.setBooking(booking);
        payment.setStatus(PaymentStatus.CAPTURED);
        payment.setRazorpayPaymentId("pay_1");
        RefundQuoteDto quote = new RefundQuoteDto(new BigDecimal("450"), new BigDecimal("337.50"),
                new BigDecimal("20"), new BigDecimal("75"), 24, "24h rule");
        when(bookingService.requireOwned(5L)).thenReturn(booking);
        when(fareService.quoteRefund(booking)).thenReturn(quote);
        when(payments.findByBookingId(5L)).thenReturn(List.of(payment));
        when(refunds.save(any(Refund.class))).thenAnswer(inv -> {
            Refund r = inv.getArgument(0);
            r.setId(9L);
            return r;
        });

        var result = service.cancel(5L, "Change of plan");

        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        assertEquals("CANCELLED", result.status());
        assertEquals("PROCESSED", result.refundStatus());
        assertEquals(PaymentStatus.REFUNDED, payment.getStatus());
        verify(seatAllocation).release(booking, ReservationStatus.CONFIRMED);
        verify(seatAllocation).release(booking, ReservationStatus.HOLD);
        verify(notifications).notify(any(), eq("Booking cancelled"), anyString(), eq("BOOKING_CANCELLED"), any());
        verify(notifications).notify(any(), eq("Refund processed"), anyString(), eq("REFUND_STATUS"), any());
        verify(waitlist).promoteFor(1L, booking.getJourneyDate(), "3A");
    }

    @Test
    void alreadyCancelledBookingCannotBeCancelledAgain() {
        BookingService bookingService = mock(BookingService.class);
        Booking booking = TestFixtures.booking(5L, TestFixtures.train(1L, "12009"),
                TestFixtures.user(2L), "PNR1234567");
        booking.setStatus(BookingStatus.CANCELLED);
        when(bookingService.requireOwned(5L)).thenReturn(booking);
        CancellationService service = new CancellationService(bookingService, mock(FareService.class),
                mock(SeatAllocationService.class), mock(NotificationService.class), mock(PaymentRepository.class),
                mock(RefundRepository.class), mock(BookingRepository.class),
                mock(BookingPassengerRepository.class), mock(WaitlistService.class), mock(RazorpayGateway.class),
                mock(RazorpayProperties.class), new AppProperties());
        assertThrows(com.bookbyown.backend.exception.ApiException.class, () -> service.cancel(5L, "again"));
    }
}
