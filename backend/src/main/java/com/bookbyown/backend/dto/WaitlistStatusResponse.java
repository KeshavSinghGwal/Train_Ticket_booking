package com.bookbyown.backend.dto;

public record WaitlistStatusResponse(
        Long bookingId,
        String pnr,
        String bookingStatus,
        Long waitlistId,
        int queuePosition,
        String waitlistStatus,
        String message
) {}
