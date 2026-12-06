package com.bookbyown.backend.dto;

public record CoachDto(Long id, Long trainId, String classCode, String coachNumber,
                       int seatRows, int seatsPerRow, String positionNote) {}
