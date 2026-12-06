package com.bookbyown.backend.dto;

public record BookingPassengerDto(
        Long id,
        String name,
        int age,
        String gender,
        String seatPreference,
        String coachNumber,
        String seatNumber,
        String status
) {}
