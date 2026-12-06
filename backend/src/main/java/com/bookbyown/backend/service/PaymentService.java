package com.bookbyown.backend.service;

import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.config.RazorpayProperties;
import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.integration.RazorpayGateway;
import com.bookbyown.backend.repository.*;
import com.bookbyown.backend.security.CurrentUser;
import com.bookbyown.backend.util.BookingStateMachine;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Payment orchestration: order creation, idempotent verification, webhooks and failure cleanup. */
@Service
public class PaymentService {
    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private final PaymentRepository payments;
    private final PaymentEventRepository events;
    private final BookingRepository bookings;
    private final BookingService bookingService;
    private final SeatAllocationService seatAllocation;
    private final NotificationService notifications;
    private final RazorpayGateway gateway;
    private final RazorpayProperties razorpayProperties;
    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;

    public PaymentService(PaymentRepository payments, PaymentEventRepository events, BookingRepository bookings,
                          BookingService bookingService, SeatAllocationService seatAllocation,
                          NotificationService notifications, RazorpayGateway gateway,
                          RazorpayProperties razorpayProperties, AppProperties appProperties,
                          ObjectMapper objectMapper) {
        this.payments = payments;
        this.events = events;
        this.bookings = bookings;
        this.bookingService = bookingService;
        this.seatAllocation = seatAllocation;
        this.notifications = notifications;
        this.gateway = gateway;
        this.razorpayProperties = razorpayProperties;
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public CreateOrderResponse createOrder(Long bookingId, String idempotencyKey) {
        Booking booking = bookingService.requireOwned(bookingId);
        if (booking.getStatus() != BookingStatus.PENDING)
            throw ApiException.conflict("Payment order can only be created for a pending booking");

        String key = (idempotencyKey == null || idempotencyKey.isBlank())
                ? "order-booking-" + bookingId : idempotencyKey;
        Optional<Payment> existing = payments.findByIdempotencyKey(key);
        if (existing.isPresent()) return toOrderResponse(existing.get());

        boolean demo = appProperties.isDemoMode() && !razorpayProperties.isConfigured();
        String orderId = demo
                ? "order_demo_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16)
                : gateway.createOrder(booking.getTotalAmount(), booking.getPnr());

        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setRazorpayOrderId(orderId);
        payment.setAmount(booking.getTotalAmount());
        payment.setIdempotencyKey(key);
        payment.setStatus(PaymentStatus.CREATED);
        payment = payments.save(payment);
        return toOrderResponse(payment);
    }

    @Transactional
    public PaymentResponse verify(VerifyPaymentRequest request) {
        Payment payment = payments.findByRazorpayOrderId(request.razorpayOrderId())
                .orElseThrow(() -> ApiException.notFound("Payment order not found"));
        Booking booking = bookingService.requireOwned(payment.getBooking().getId());

        if (payment.getStatus() == PaymentStatus.CAPTURED && booking.getStatus() == BookingStatus.CONFIRMED)
            return toPaymentResponse(payment); // idempotent replay

        boolean demoOrder = payment.getRazorpayOrderId().startsWith("order_demo_");
        boolean valid = demoOrder && appProperties.isDemoMode()
                ? ("demo_" + request.razorpayPaymentId()).equals(request.signature())
                : gateway.verifyCheckoutSignature(request.razorpayOrderId(),
                        request.razorpayPaymentId(), request.signature());

        if (!valid) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason("Signature verification failed");
            payments.save(payment);
            notifications.notify(booking.getUser(), "Payment failed",
                    "Signature verification failed for booking " + booking.getPnr(),
                    "PAYMENT_FAILED", Map.of("pnr", booking.getPnr()));
            throw ApiException.badRequest("Payment signature verification failed");
        }

        payment.setRazorpayPaymentId(request.razorpayPaymentId());
        payment.setSignature(request.signature());
        payment.setStatus(PaymentStatus.CAPTURED);
        payments.save(payment);
        confirmBooking(booking, request.razorpayPaymentId());
        return toPaymentResponse(payment);
    }

    @Transactional
    public MessageResponse simulateFailure(DemoPaymentRequest request) {
        Payment payment = payments.findByRazorpayOrderId(request.orderId())
                .orElseThrow(() -> ApiException.notFound("Payment order not found"));
        String reason = request.reason() == null ? "Simulated payment failure" : request.reason();
        fail(payment, reason);
        return new MessageResponse("Payment failure simulated and seat hold released");
    }

    @Transactional
    public MessageResponse handleWebhook(String rawBody, String signature) {
        if (!gateway.verifyWebhookSignature(rawBody, signature))
            throw ApiException.badRequest("Invalid Razorpay webhook signature");

        JsonNode body;
        try { body = objectMapper.readTree(rawBody); }
        catch (Exception e) { throw ApiException.badRequest("Malformed webhook payload"); }

        String eventType = body.path("event").asText("unknown");
        JsonNode entity = body.path("payload").path("payment").path("entity");
        String paymentId = entity.path("id").asText(null);
        String orderId = entity.path("order_id").asText(null);
        String eventId = (paymentId == null ? UUID.randomUUID().toString() : paymentId) + "-" + eventType;
        if (events.existsByEventIdAndEventType(eventId, eventType))
            return new MessageResponse("Webhook already processed");

        PaymentEvent recorded = new PaymentEvent();
        recorded.setEventId(eventId);
        recorded.setEventType(eventType);
        recorded.setSignatureOk(true);
        try { recorded.setPayload(objectMapper.readValue(rawBody, Map.class)); } catch (Exception ignored) {}
        events.save(recorded);

        Optional<Payment> payment = Optional.empty();
        if (paymentId != null) payment = payments.findByRazorpayPaymentId(paymentId);
        if (payment.isEmpty() && orderId != null) payment = payments.findByRazorpayOrderId(orderId);

        if (payment.isPresent()) {
            Payment p = payment.get();
            switch (eventType) {
                case "payment.captured" -> {
                    p.setRazorpayPaymentId(paymentId);
                    p.setStatus(PaymentStatus.CAPTURED);
                    payments.save(p);
                    if (p.getBooking().getStatus() == BookingStatus.PENDING)
                        confirmBooking(p.getBooking(), paymentId);
                }
                case "payment.failed" -> fail(p, entity.path("error_description").asText("Payment failed via webhook"));
                case "refund.processed" -> {
                    String refundId = body.path("payload").path("refund").path("entity").path("id").asText();
                    p.setStatus(PaymentStatus.REFUNDED);
                    payments.save(p);
                    notifications.notify(p.getBooking().getUser(), "Refund processed",
                            "Refund " + refundId + " was processed for booking " + p.getBooking().getPnr(),
                            "REFUND_STATUS", Map.of("pnr", p.getBooking().getPnr(), "refundId", refundId));
                }
                default -> log.info("Ignored webhook event {}", eventType);
            }
        }
        return new MessageResponse("Webhook processed: " + eventType);
    }

    @Transactional
    public void markCaptureFailed(Payment payment, String reason) { fail(payment, reason); }

    private void confirmBooking(Booking booking, String paymentId) {
        if (booking.getStatus() == BookingStatus.CONFIRMED) return;
        BookingStateMachine.validate(booking.getStatus(), BookingStatus.CONFIRMED);
        seatAllocation.confirmSeats(booking);
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setConfirmedAt(Instant.now());
        booking.getPassengers().forEach(p -> p.setStatus(PassengerStatus.CONFIRMED));
        bookings.save(booking);

        Map<String, String> data = Map.of("pnr", booking.getPnr(), "paymentId", String.valueOf(paymentId));
        notifications.notify(booking.getUser(), "Booking confirmed",
                "Your booking " + booking.getPnr() + " is confirmed. Download your QR ticket in the app.",
                "BOOKING_CONFIRMED", data);
        notifications.notify(booking.getUser(), "Payment confirmed",
                "Payment of " + booking.getTotalAmount() + " INR received for " + booking.getPnr(),
                "PAYMENT_CONFIRMED", data);
    }

    private void fail(Payment payment, String reason) {
        if (payment.getStatus() == PaymentStatus.CAPTURED) return;
        payment.setStatus(PaymentStatus.FAILED);
        payment.setFailureReason(reason);
        payments.save(payment);
        Booking booking = payment.getBooking();
        if (booking.getStatus() == BookingStatus.PENDING) {
            seatAllocation.release(booking, ReservationStatus.HOLD);
            booking.setStatus(BookingStatus.CANCELLED);
            booking.setCancelledAt(Instant.now());
            bookings.save(booking);
            booking.getPassengers().forEach(p -> p.setStatus(PassengerStatus.CANCELLED));
        }
        notifications.notify(booking.getUser(), "Payment failed",
                reason + " for booking " + booking.getPnr() + ". Held seats were released.",
                "PAYMENT_FAILED", Map.of("pnr", booking.getPnr()));
    }

    private CreateOrderResponse toOrderResponse(Payment p) {
        boolean demo = p.getRazorpayOrderId().startsWith("order_demo_");
        return new CreateOrderResponse(p.getRazorpayOrderId(), p.getAmount(), p.getCurrency(),
                demo ? "demo_key" : razorpayProperties.getKeyId(), p.getBooking().getId(), demo,
                demo ? "Demo mode: use the simulated checkout; no real money is charged."
                     : "Razorpay TEST mode order.");
    }

    private PaymentResponse toPaymentResponse(Payment p) {
        return new PaymentResponse(p.getId(), p.getBooking().getId(), p.getRazorpayOrderId(),
                p.getRazorpayPaymentId(), p.getAmount(), p.getStatus().name(), p.getFailureReason());
    }
}
