package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.BookingRequest;
import com.bookbyown.backend.dto.BookingResponse;
import com.bookbyown.backend.dto.WaitlistStatusResponse;
import com.bookbyown.backend.service.WaitlistService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/waitlist")
@Tag(name = "Waitlist")
public class WaitlistController {
    private final WaitlistService service;

    public WaitlistController(WaitlistService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingResponse join(@Valid @RequestBody BookingRequest request) { return service.join(request); }

    @GetMapping("/{bookingId}")
    public WaitlistStatusResponse status(@PathVariable Long bookingId) { return service.status(bookingId); }
}
