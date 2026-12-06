package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.MessageResponse;
import com.bookbyown.backend.dto.StationDto;
import com.bookbyown.backend.service.StationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Tag(name = "Stations")
public class StationController {
    private final StationService service;

    public StationController(StationService service) { this.service = service; }

    @GetMapping("/api/stations")
    public List<StationDto> all() { return service.all(); }

    @GetMapping("/api/stations/search")
    public List<StationDto> search(@RequestParam(required = false) String q) { return service.search(q); }

    @GetMapping("/api/stations/popular")
    public List<StationDto> popular() { return service.popular(); }

    @GetMapping("/api/stations/{code}")
    public StationDto byCode(@PathVariable String code) { return service.byCode(code); }

    @PostMapping("/api/admin/stations")
    @ResponseStatus(HttpStatus.CREATED)
    public StationDto create(@Valid @RequestBody StationDto request) { return service.create(request); }

    @PutMapping("/api/admin/stations/{id}")
    public StationDto update(@PathVariable Long id, @Valid @RequestBody StationDto request) {
        return service.update(id, request);
    }

    @DeleteMapping("/api/admin/stations/{id}")
    public MessageResponse delete(@PathVariable Long id) {
        service.delete(id);
        return new MessageResponse("Station deleted");
    }
}
