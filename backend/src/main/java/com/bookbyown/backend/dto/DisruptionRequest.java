package com.bookbyown.backend.dto;

import com.bookbyown.backend.entity.DisruptionType;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record DisruptionRequest(
        @NotNull Long trainId,
        @NotNull LocalDate journeyDate,
        @NotNull DisruptionType type,
        Integer delayMinutes,
        String reason
) {}
