package com.bookbyown.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OtpRequest(
        @NotBlank String destination,
        @Pattern(regexp = "VERIFY|RESET_PASSWORD", message = "purpose must be VERIFY or RESET_PASSWORD")
        String purpose
) {}
