package com.bookbyown.backend.service;

import com.bookbyown.backend.dto.StationDto;
import com.bookbyown.backend.entity.Station;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.StationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class StationService {
    private final StationRepository repository;

    public StationService(StationRepository repository) { this.repository = repository; }

    public List<StationDto> all() {
        return repository.findAll().stream().map(this::toDto).collect(Collectors.toList());
    }

    public List<StationDto> popular() {
        return repository.findTop8ByOrderByIdAsc().stream().map(this::toDto).collect(Collectors.toList());
    }

    public List<StationDto> search(String query) {
        if (query == null || query.isBlank()) return popular();
        String q = "%" + query.trim() + "%";
        return repository.findByNameContainingIgnoreCaseOrCityContainingIgnoreCaseOrCodeContainingIgnoreCase(q, q, q)
                .stream().map(this::toDto).collect(Collectors.toList());
    }

    public StationDto byCode(String code) {
        return repository.findByCodeIgnoreCase(code)
                .map(this::toDto)
                .orElseThrow(() -> ApiException.notFound("Station not found: " + code));
    }

    public Station requireByCode(String code) {
        return repository.findByCodeIgnoreCase(code)
                .orElseThrow(() -> ApiException.notFound("Station not found: " + code));
    }

    @Transactional
    public StationDto create(StationDto request) {
        if (request.code() == null || request.name() == null || request.city() == null)
            throw ApiException.badRequest("code, name and city are required");
        if (repository.findByCodeIgnoreCase(request.code()).isPresent())
            throw ApiException.conflict("Station code already exists");
        Station station = new Station();
        station.setCode(request.code().toUpperCase());
        station.setName(request.name());
        station.setCity(request.city());
        station.setState(request.state());
        return toDto(repository.save(station));
    }

    @Transactional
    public StationDto update(Long id, StationDto request) {
        Station station = repository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Station not found"));
        if (request.name() != null) station.setName(request.name());
        if (request.city() != null) station.setCity(request.city());
        if (request.state() != null) station.setState(request.state());
        return toDto(repository.save(station));
    }

    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) throw ApiException.notFound("Station not found");
        try { repository.deleteById(id); }
        catch (Exception e) { throw ApiException.conflict("Station is referenced by trains or bookings"); }
    }

    public StationDto toDto(Station s) {
        return new StationDto(s.getId(), s.getCode(), s.getName(), s.getCity(), s.getState());
    }
}
