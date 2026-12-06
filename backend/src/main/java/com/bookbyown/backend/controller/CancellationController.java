package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.CancellationResponse;
import com.bookbyown.backend.dto.RefundQuoteDto;
import com.bookbyown.backend.service.CancellationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
@Tag(name = "Cancellation and refunds")
public class CancellationController {
    private final CancellationService service;

    public CancellationController(CancellationService service) { this.service = service; }

    @GetMapping("/{id}/refund-quote")
    public RefundQuoteDto quote(@PathVariable Long id) { return service.quote(id); }

    @PostMapping("/{id}/cancel")
    public CancellationResponse cancel(@PathVariable Long id,
                                       @RequestParam(required = false) String reason) {
        return service.cancel(id, reason);
    }
}
