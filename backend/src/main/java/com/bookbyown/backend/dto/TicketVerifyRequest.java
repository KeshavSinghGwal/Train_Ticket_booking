package com.bookbyown.backend.dto;

import jakarta.validation.constraints.NotBlank;

public record TicketVerifyRequest(@NotBlank String payload) {}
