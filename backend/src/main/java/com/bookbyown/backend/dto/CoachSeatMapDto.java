package com.bookbyown.backend.dto;

import java.util.List;

public record CoachSeatMapDto(
        Long coachId,
        String coachNumber,
        String classCode,
        String positionNote,
        List<SeatDto> seats
) {}
