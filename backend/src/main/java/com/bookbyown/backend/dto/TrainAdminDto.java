package com.bookbyown.backend.dto;

import java.util.List;

public record TrainAdminDto(Long id, String number, String name, String trainType,
                            boolean active, List<StopDto> stops) {}
