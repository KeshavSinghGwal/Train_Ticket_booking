package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.service.AdminService;
import com.bookbyown.backend.service.BookingService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Administration", description = "All endpoints require ROLE_ADMIN")
public class AdminController {
    private final AdminService service;
    private final BookingService bookings;

    public AdminController(AdminService service, BookingService bookings) {
        this.service = service;
        this.bookings = bookings;
    }

    @GetMapping("/stats")
    public AdminStatsDto stats() { return service.stats(); }

    @GetMapping("/users")
    public List<AdminUserDto> users() { return service.users(); }

    @GetMapping("/bookings")
    public PageResponse<BookingResponse> bookings(
            @PageableDefault(size = 20, sort = "createdAt", direction = org.springframework.data.domain.Sort.Direction.DESC)
            Pageable pageable) {
        return bookings.allBookings(pageable);
    }

    @GetMapping("/payments")
    public List<PaymentAdminDto> payments() { return service.payments(); }

    @GetMapping("/refunds")
    public List<RefundAdminDto> refunds() { return service.refunds(); }

    @GetMapping("/waitlist")
    public List<WaitlistAdminDto> waitlist() { return service.waitlist(); }

    @PostMapping("/trains")
    @ResponseStatus(HttpStatus.CREATED)
    public TrainAdminDto createTrain(@Valid @RequestBody TrainUpsertRequest request) {
        return service.upsertTrain(null, request);
    }

    @PutMapping("/trains/{id}")
    public TrainAdminDto updateTrain(@PathVariable Long id, @Valid @RequestBody TrainUpsertRequest request) {
        return service.upsertTrain(id, request);
    }

    @DeleteMapping("/trains/{id}")
    public MessageResponse deleteTrain(@PathVariable Long id) {
        service.deleteTrain(id);
        return new MessageResponse("Train deleted");
    }

    @PostMapping("/coaches")
    @ResponseStatus(HttpStatus.CREATED)
    public CoachDto createCoach(@Valid @RequestBody CoachUpsertRequest request) {
        return service.upsertCoach(request);
    }

    @GetMapping("/fare-rules")
    public List<FareRuleDto> fareRules() { return service.fareRules(); }

    @PostMapping("/fare-rules")
    public FareRuleDto saveFareRule(@Valid @RequestBody FareRuleRequest request) {
        return service.upsertFareRule(request);
    }

    @GetMapping("/cancellation-rules")
    public List<CancellationRuleDto> cancellationRules() { return service.cancellationRules(); }

    @PostMapping("/cancellation-rules")
    public CancellationRuleDto saveCancellationRule(@Valid @RequestBody CancellationRuleRequest request) {
        return service.upsertCancellationRule(request);
    }
}
