package com.bookbyown.backend.service;

import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.config.RazorpayProperties;
import com.bookbyown.backend.dto.CancellationResponse;
import com.bookbyown.backend.dto.RefundQuoteDto;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.integration.RazorpayGateway;
import com.bookbyown.backend.repository.*;
import com.bookbyown.backend.util.BookingStateMachine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CancellationService {
    private static final Logger log = LoggerFactory.getLogger(CancellationService.class);
    private final BookingService bookingService;
    private final FareService fareService;
    private final SeatAllocationService seatAllocation;
    private final NotificationService notifications;
    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final BookingRepository bookings;
    private final BookingPassengerRepository passengers;
    private final WaitlistService waitlistService;
    private final RazorpayGateway gateway;
    private final RazorpayProperties razorpayProperties;
    private final AppProperties appProperties;

    public CancellationService(BookingService bookingService, FareService fareService,
                               SeatAllocationService seatAllocation, NotificationService notifications,
                               PaymentRepository payments, RefundRepository refunds, BookingRepository bookings,
                               BookingPassengerRepository passengers, WaitlistService waitlistService,
                               RazorpayGateway gateway, RazorpayProperties razorpayProperties,
                               AppProperties appProperties) {
        this.bookingService = bookingService;
        this.fareService = fareService;
        this.seatAllocation = seatAllocation;
        this.notifications = notifications;
        this.payments = payments;
        this.refunds = refunds;
        this.bookings = bookings;
        this.passengers = passengers;
        this.waitlistService = waitlistService;
        this.gateway = gateway;
        this.razorpayProperties = razorpayProperties;
        this.appProperties = appProperties;
    }

    @Transactional(readOnly = true)
    public RefundQuoteDto quote(Long bookingId) {
        return fareService.quoteRefund(bookingService.requireOwned(bookingId));
    }

    @Transactional
    public CancellationResponse cancel(Long bookingId, String reason) {
        Booking booking = bookingService.requireOwned(bookingId);
        if (booking.getStatus() == BookingStatus.CANCELLED)
            throw ApiException.conflict("Booking is already cancelled");
        BookingStateMachine.validate(booking.getStatus(), BookingStatus.CANCELLED);

        RefundQuoteDto quote = fareService.quoteRefund(booking);
        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancelledAt(Instant.now());
        bookings.save(booking);
        seatAllocation.release(booking, ReservationStatus.CONFIRMED);
        seatAllocation.release(booking, ReservationStatus.HOLD);
        passengers.findByBookingId(booking.getId()).forEach(p -> {
            p.setStatus(PassengerStatus.CANCELLED);
            passengers.save(p);
        });

        Refund refund = null;
        List<Payment> captured = payments.findByBookingId(booking.getId()).stream()
                .filter(p -> p.getStatus() == PaymentStatus.CAPTURED).toList();
        if (!captured.isEmpty()) {
            Payment payment = captured.get(captured.size() - 1);
            refund = new Refund();
            refund.setBooking(booking);
            refund.setPayment(payment);
            refund.setAmount(quote.estimatedRefund());
            refund.setStatus(RefundStatus.PENDING);
            refund.setReason(reason);
            refund = refunds.save(refund);
            processRefund(refund, payment, reason);
        }

        notifications.notify(booking.getUser(), "Booking cancelled",
                "Booking " + booking.getPnr() + " was cancelled. Held seats have been released.",
                "BOOKING_CANCELLED", Map.of("pnr", booking.getPnr()));
        waitlistService.promoteFor(booking.getTrain().getId(), booking.getJourneyDate(),
                booking.getTravelClass());

        return new CancellationResponse(booking.getId(), booking.getPnr(), booking.getStatus().name(),
                quote.estimatedRefund(), refund == null ? null : refund.getId(),
                refund == null ? "NOT_APPLICABLE" : refund.getStatus().name(),
                "Cancellation completed. Eligible waitlisted passengers were considered for promotion.");
    }

    private void processRefund(Refund refund, Payment payment, String reason) {
        boolean demo = appProperties.isDemoMode() && !razorpayProperties.isConfigured();
        try {
            String refundId = demo
                    ? "demo_refund_" + UUID.randomUUID().toString().substring(0, 8)
                    : gateway.createRefund(payment.getRazorpayPaymentId(), refund.getAmount(), reason);
            refund.setRazorpayRefundId(refundId);
            refund.setStatus(RefundStatus.PROCESSED);
            refund.setProcessedAt(Instant.now());
            refunds.save(refund);
            payment.setStatus(PaymentStatus.REFUNDED);
            payments.save(payment);
            notifications.notify(refund.getBooking().getUser(), "Refund processed",
                    "Refund of " + refund.getAmount() + " INR processed for "
                            + refund.getBooking().getPnr(),
                    "REFUND_STATUS", Map.of("pnr", refund.getBooking().getPnr(), "refundId", refundId));
        } catch (Exception e) {
            log.error("Refund processing failed for booking {}", refund.getBooking().getPnr(), e);
            refund.setStatus(RefundStatus.FAILED);
            refunds.save(refund);
            notifications.notify(refund.getBooking().getUser(), "Refund delayed",
                    "We could not process the refund automatically. Support will contact you.",
                    "REFUND_STATUS", Map.of("pnr", refund.getBooking().getPnr()));
        }
    }
}
