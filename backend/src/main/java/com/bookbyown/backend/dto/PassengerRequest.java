package com.bookbyown.backend.dto;

import com.bookbyown.backend.entity.Gender;
import jakarta.validation.constraints.*;

public record PassengerRequest(
        @NotBlank @Size(max = 120) String name,
        @Min(1) @Max(120) int age,
        @NotNull Gender gender,
        @Pattern(regexp = "^$|WINDOW|AISLE|NO_PREFERENCE") String seatPreference
) {}
