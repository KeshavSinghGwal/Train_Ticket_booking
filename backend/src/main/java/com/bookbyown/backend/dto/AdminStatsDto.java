package com.bookbyown.backend.dto;

import java.math.BigDecimal;

public record AdminStatsDto(
        long users,
        long trains,
        long stations,
        long bookings,
        long confirmedBookings,
        long waitlistedBookings,
        long cancelledBookings,
        long capturedPayments,
        BigDecimal revenue,
        long processedRefunds,
        BigDecimal refundedAmount,
        long activeWaitlistEntries
) {}
