package com.bookbyown.backend.dto;

import java.time.LocalDate;

public record WaitlistAdminDto(
        Long id,
        String pnr,
        String trainNumber,
        LocalDate journeyDate,
        String classCode,
        int queuePosition,
        String status
) {}
