package com.bookbyown.backend.service;

import com.bookbyown.backend.TestFixtures;
import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.config.RazorpayProperties;
import com.bookbyown.backend.dto.CreateOrderResponse;
import com.bookbyown.backend.dto.VerifyPaymentRequest;
import com.bookbyown.backend.entity.Booking;
import com.bookbyown.backend.entity.BookingStatus;
import com.bookbyown.backend.entity.Payment;
import com.bookbyown.backend.entity.PaymentStatus;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.integration.RazorpayGateway;
import com.bookbyown.backend.repository.BookingRepository;
import com.bookbyown.backend.repository.PaymentEventRepository;
import com.bookbyown.backend.repository.PaymentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PaymentServiceTest {
    private PaymentRepository payments;
    private BookingRepository bookings;
    private BookingService bookingService;
    private SeatAllocationService seats;
    private NotificationService notifications;
    private RazorpayGateway gateway;
    private RazorpayProperties razorpayProperties;
    private PaymentService service;
    private Booking booking;

    @BeforeEach
    void setUp() {
        payments = mock(PaymentRepository.class);
        bookings = mock(BookingRepository.class);
        bookingService = mock(BookingService.class);
        seats = mock(SeatAllocationService.class);
        notifications = mock(NotificationService.class);
        gateway = mock(RazorpayGateway.class);
        razorpayProperties = mock(RazorpayProperties.class);

        AppProperties appProperties = new AppProperties();
        appProperties.setDemoMode(false);
        service = new PaymentService(payments, mock(PaymentEventRepository.class), bookings,
                bookingService, seats, notifications, gateway, razorpayProperties, appProperties,
                new ObjectMapper());

        booking = TestFixtures.booking(5L, TestFixtures.train(1L, "12009"),
                TestFixtures.user(2L), "PNR1234567");
        booking.setStatus(BookingStatus.PENDING);
    }

    @Test
    void orderCreationIsIdempotent() {
        Payment existing = new Payment();
        existing.setBooking(booking);
        existing.setRazorpayOrderId("order_1");
        existing.setAmount(booking.getTotalAmount());
        existing.setIdempotencyKey("idem-1");
        when(bookingService.requireOwned(5L)).thenReturn(booking);
        when(payments.findByIdempotencyKey("idem-1")).thenReturn(Optional.of(existing));

        CreateOrderResponse response = service.createOrder(5L, "idem-1");

        assertEquals("order_1", response.orderId());
        verify(gateway, never()).createOrder(any(), anyString());
    }

    @Test
    void invalidSignatureMarksPaymentFailedAndNotifies() {
        Payment payment = payment();
        when(payments.findByRazorpayOrderId("order_1")).thenReturn(Optional.of(payment));
        when(bookingService.requireOwned(5L)).thenReturn(booking);
        when(gateway.verifyCheckoutSignature(anyString(), anyString(), anyString())).thenReturn(false);

        ApiException ex = assertThrows(ApiException.class, () -> service.verify(
                new VerifyPaymentRequest(5L, "order_1", "pay_1", "bad-signature")));
        assertTrue(ex.getMessage().contains("signature"));
        assertEquals(PaymentStatus.FAILED, payment.getStatus());
        verify(notifications).notify(any(), eq("Payment failed"), anyString(), eq("PAYMENT_FAILED"), any());
        verify(seats, never()).confirmSeats(any());
    }

    @Test
    void validSignatureConfirmsBookingExactlyOnce() {
        Payment payment = payment();
        when(payments.findByRazorpayOrderId("order_1")).thenReturn(Optional.of(payment));
        when(bookingService.requireOwned(5L)).thenReturn(booking);
        when(gateway.verifyCheckoutSignature(anyString(), anyString(), anyString())).thenReturn(true);

        service.verify(new VerifyPaymentRequest(5L, "order_1", "pay_1", "good"));
        service.verify(new VerifyPaymentRequest(5L, "order_1", "pay_1", "good"));

        assertEquals(PaymentStatus.CAPTURED, payment.getStatus());
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        verify(seats, times(1)).confirmSeats(booking);
        verify(notifications).notify(any(), eq("Booking confirmed"), anyString(), eq("BOOKING_CONFIRMED"), any());
        verify(notifications).notify(any(), eq("Payment confirmed"), anyString(), eq("PAYMENT_CONFIRMED"), any());
    }

    @Test
    void webhookRejectsInvalidSignature() {
        ApiException ex = assertThrows(ApiException.class,
                () -> service.handleWebhook("{}", "bad"));
        assertEquals(400, ex.getStatus().value());
    }

    @Test
    void webhookIsIdempotentForDuplicateEvent() {
        when(gateway.verifyWebhookSignature(anyString(), eq("sig"))).thenReturn(true);
        PaymentEventRepository events = mock(PaymentEventRepository.class);
        when(events.existsByEventIdAndEventType(anyString(), anyString())).thenReturn(true);
        PaymentService svc = new PaymentService(payments, events, bookings, bookingService, seats,
                notifications, gateway, razorpayProperties, new AppProperties(), new ObjectMapper());
        String body = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_1\"}}}}";
        assertTrue(svc.handleWebhook(body, "sig").message().contains("already processed"));
        verify(events, never()).save(any());
    }

    private Payment payment() {
        Payment p = new Payment();
        p.setId(1L);
        p.setBooking(booking);
        p.setRazorpayOrderId("order_1");
        p.setAmount(new BigDecimal("450"));
        p.setStatus(PaymentStatus.CREATED);
        p.setIdempotencyKey("k");
        return p;
    }
}
