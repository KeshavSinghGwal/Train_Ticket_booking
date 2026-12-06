package com.bookbyown.backend.dto;

import java.util.List;

public record AdminUserDto(
        Long id,
        String email,
        String mobile,
        String fullName,
        boolean verified,
        boolean enabled,
        List<String> roles
) {}
