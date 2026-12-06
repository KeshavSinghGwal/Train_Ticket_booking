package com.bookbyown.backend.dto;

import java.util.List;

public record TrainDetailsResponse(
        Long trainId,
        String trainNumber,
        String trainName,
        String trainType,
        List<StopDto> stops,
        List<AvailableClassDto> classes,
        String disclaimer
) {}
