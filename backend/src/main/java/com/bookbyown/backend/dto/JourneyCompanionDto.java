package com.bookbyown.backend.dto;

import java.time.LocalDateTime;
import java.util.List;

public record JourneyCompanionDto(
        BookingResponse booking,
        LocalDateTime scheduledDeparture,
        long minutesUntilDeparture,
        List<String> boardingChecklist,
        String coachNumber,
        String seatNumbers,
        String demonstrationNote,
        boolean ticketDownloadable
) {}
