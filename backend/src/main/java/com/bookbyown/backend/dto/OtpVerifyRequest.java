package com.bookbyown.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record OtpVerifyRequest(
        @NotBlank String destination,
        @NotBlank @Pattern(regexp = "[0-9]{6}") String code,
        @Pattern(regexp = "VERIFY|RESET_PASSWORD") String purpose
) {}
