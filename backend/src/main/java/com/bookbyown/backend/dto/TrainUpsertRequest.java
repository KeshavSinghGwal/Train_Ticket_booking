package com.bookbyown.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record TrainUpsertRequest(
        @NotBlank String number,
        @NotBlank String name,
        String trainType,
        boolean active,
        @Valid List<StopUpsertRequest> stops
) {}
