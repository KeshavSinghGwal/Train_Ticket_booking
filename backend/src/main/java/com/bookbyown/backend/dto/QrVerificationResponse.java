package com.bookbyown.backend.dto;

public record QrVerificationResponse(boolean authentic, String pnr, String status, String message) {}
