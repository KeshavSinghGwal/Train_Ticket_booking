package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.DisruptionRequest;
import com.bookbyown.backend.dto.DisruptionResponse;
import com.bookbyown.backend.service.DisruptionService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@Tag(name = "Disruption recovery")
public class DisruptionController {
    private final DisruptionService service;

    public DisruptionController(DisruptionService service) { this.service = service; }

    @PostMapping("/api/admin/disruptions")
    @ResponseStatus(HttpStatus.CREATED)
    public DisruptionResponse report(@Valid @RequestBody DisruptionRequest request) {
        return service.report(request);
    }

    @GetMapping("/api/disruptions")
    public List<DisruptionResponse> history(@RequestParam(required = false) Long trainId,
                                            @RequestParam(required = false) LocalDate from,
                                            @RequestParam(required = false) LocalDate to) {
        return service.history(trainId, from, to);
    }
}
