package com.bookbyown.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank @Size(max = 120) String fullName,
        @Email @Size(max = 160) String email,
        @Pattern(regexp = "^$|^[6-9][0-9]{9}$", message = "Invalid Indian mobile number") String mobile,
        @NotBlank @Size(min = 8, max = 72) String password
) {}
