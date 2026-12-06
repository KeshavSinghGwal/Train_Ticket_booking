package com.bookbyown.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record AlternativeJourneyRequest(
        @NotBlank String from,
        @NotBlank String to,
        @NotNull LocalDate date,
        String classCode,
        Integer maxResults
) {}
