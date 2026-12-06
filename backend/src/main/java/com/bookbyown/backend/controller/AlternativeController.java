package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.AlternativeJourney;
import com.bookbyown.backend.dto.AlternativeJourneyRequest;
import com.bookbyown.backend.service.AlternativeJourneyService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/alternatives")
@Tag(name = "Alternative journey planner", description = "Connecting journeys with a minimum transfer buffer")
public class AlternativeController {
    private final AlternativeJourneyService service;

    public AlternativeController(AlternativeJourneyService service) { this.service = service; }

    @PostMapping("/search")
    public List<AlternativeJourney> search(@Valid @RequestBody AlternativeJourneyRequest request) {
        return service.find(request.from(), request.to(), request.date(), request.classCode(),
                request.maxResults() == null ? 5 : request.maxResults());
    }
}
