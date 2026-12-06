package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Payments", description = "Razorpay TEST-mode orders, verification and webhooks")
public class PaymentController {
    private final PaymentService service;

    public PaymentController(PaymentService service) { this.service = service; }

    @PostMapping("/api/payments/orders/{bookingId}")
    @Operation(summary = "Create an idempotent Razorpay order for a pending booking")
    public CreateOrderResponse createOrder(@PathVariable Long bookingId,
                                           @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return service.createOrder(bookingId, key);
    }

    @PostMapping("/api/payments/verify")
    @Operation(summary = "Verify checkout signature and confirm the booking exactly once")
    public PaymentResponse verify(@Valid @RequestBody VerifyPaymentRequest request) {
        return service.verify(request);
    }

    @PostMapping("/api/payments/demo/failure")
    @Operation(summary = "Demo-only: simulate a failed payment and release the seat hold")
    public MessageResponse simulateFailure(@Valid @RequestBody DemoPaymentRequest request) {
        return service.simulateFailure(request);
    }

    @PostMapping("/api/webhooks/razorpay")
    @Operation(summary = "Signature-verified, idempotent Razorpay webhook receiver")
    public MessageResponse webhook(@RequestBody String rawBody,
                                   @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature) {
        return service.handleWebhook(rawBody, signature);
    }
}
