package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.BookingRequest;
import com.bookbyown.backend.dto.BookingResponse;
import com.bookbyown.backend.dto.PageResponse;
import com.bookbyown.backend.service.BookingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
@Tag(name = "Bookings", description = "Create holds, view bookings and PNR enquiry")
public class BookingController {
    private final BookingService service;

    public BookingController(BookingService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a booking with a temporary seat hold (10 minute default)")
    public BookingResponse create(@Valid @RequestBody BookingRequest request) {
        return service.create(request);
    }

    @GetMapping
    public PageResponse<BookingResponse> myBookings(
            @PageableDefault(size = 10, sort = "createdAt", direction = org.springframework.data.domain.Sort.Direction.DESC)
            Pageable pageable) {
        return service.myBookings(pageable);
    }

    @GetMapping("/{id}")
    public BookingResponse byId(@PathVariable Long id) { return service.byId(id); }

    @GetMapping("/pnr/{pnr}")
    @Operation(summary = "PNR enquiry; owners and admins can view a booking by PNR")
    public BookingResponse byPnr(@PathVariable String pnr) { return service.byPnr(pnr); }
}
