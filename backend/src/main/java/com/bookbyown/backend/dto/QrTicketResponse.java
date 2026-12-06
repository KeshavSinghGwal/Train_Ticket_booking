package com.bookbyown.backend.dto;

import java.time.LocalDate;
import java.util.List;

public record QrTicketResponse(
        String pnr,
        String signedPayload,
        String imageBase64,
        String trainNumber,
        LocalDate journeyDate,
        List<String> passengers,
        boolean demonstrationOnly,
        String disclaimer
) {}
