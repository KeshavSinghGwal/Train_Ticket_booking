package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.entity.TrainStop;
import com.bookbyown.backend.repository.TrainStopRepository;
import com.bookbyown.backend.service.TrainService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/trains")
@Tag(name = "Trains and search", description = "Search demonstration trains, view stops and seat maps")
public class TrainController {
    private final TrainService service;
    private final TrainStopRepository stopRepository;

    public TrainController(TrainService service, TrainStopRepository stopRepository) {
        this.service = service;
        this.stopRepository = stopRepository;
    }

    @GetMapping("/search")
    @Operation(summary = "Search trains between stations on a date, with sorting and pagination")
    public Page<TrainSearchResult> search(
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam LocalDate date,
            @RequestParam(required = false) String classCode,
            @RequestParam(defaultValue = "departure") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.search(from, to, date, classCode, sortBy, sortDir, page, size);
    }

    @GetMapping("/{id}")
    public TrainDetailsResponse details(@PathVariable Long id,
                                        @RequestParam(required = false) LocalDate date,
                                        @RequestParam(required = false) String from,
                                        @RequestParam(required = false) String to) {
        return service.details(id, date, from, to);
    }

    @GetMapping("/{id}/stops")
    public List<StopDto> stops(@PathVariable Long id) {
        return stopRepository.findByTrainIdOrderByStopNumberAsc(id).stream()
                .map(s -> new StopDto(s.getStopNumber(), s.getStation().getCode(), s.getStation().getName(),
                        s.getArrivalTime(), s.getDepartureTime(), s.getDistanceKm(), s.getHaltMinutes()))
                .collect(Collectors.toList());
    }

    @GetMapping("/{id}/seats")
    public SeatMapResponse seats(@PathVariable Long id,
                                 @RequestParam LocalDate date,
                                 @RequestParam String from,
                                 @RequestParam String to,
                                 @RequestParam String classCode) {
        return service.seatMap(id, date, from, to, classCode);
    }
}
