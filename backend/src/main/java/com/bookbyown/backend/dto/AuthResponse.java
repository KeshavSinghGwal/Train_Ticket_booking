package com.bookbyown.backend.dto;

import java.util.List;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresInSeconds,
        Long userId,
        String fullName,
        List<String> roles,
        boolean verified
) {}
