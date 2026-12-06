package com.bookbyown.backend.dto;

public record RegistrationResponse(Long userId, String message, String devOtp, boolean verified) {}
