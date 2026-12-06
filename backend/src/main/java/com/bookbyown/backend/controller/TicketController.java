package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.QrTicketResponse;
import com.bookbyown.backend.dto.QrVerificationResponse;
import com.bookbyown.backend.dto.TicketVerifyRequest;
import com.bookbyown.backend.entity.Booking;
import com.bookbyown.backend.service.BookingService;
import com.bookbyown.backend.service.QrTicketService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tickets")
@Tag(name = "Digital QR tickets", description = "Signed demonstration QR tickets")
public class TicketController {
    private final QrTicketService tickets;
    private final BookingService bookings;

    public TicketController(QrTicketService tickets, BookingService bookings) {
        this.tickets = tickets;
        this.bookings = bookings;
    }

    @GetMapping("/{pnr}/qr")
    public QrTicketResponse qr(@PathVariable String pnr) {
        Booking booking = bookings.requireByPnr(pnr);
        return tickets.issue(booking);
    }

    @PostMapping("/verify")
    public QrVerificationResponse verify(@Valid @RequestBody TicketVerifyRequest request) {
        return tickets.verify(request.payload());
    }
}
