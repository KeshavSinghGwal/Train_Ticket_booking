package com.bookbyown.backend.util;

import com.bookbyown.backend.entity.BookingStatus;
import com.bookbyown.backend.exception.ApiException;

import java.util.Map;
import java.util.Set;

/** Explicit, auditable booking status transitions. */
public final class BookingStateMachine {
    private BookingStateMachine() {}

    private static final Map<BookingStatus, Set<BookingStatus>> ALLOWED = Map.of(
            BookingStatus.PENDING, Set.of(BookingStatus.CONFIRMED, BookingStatus.WAITLISTED, BookingStatus.CANCELLED),
            BookingStatus.WAITLISTED, Set.of(BookingStatus.CONFIRMED, BookingStatus.CANCELLED),
            BookingStatus.CONFIRMED, Set.of(BookingStatus.CANCELLED),
            BookingStatus.CANCELLED, Set.of()
    );

    public static void validate(BookingStatus from, BookingStatus to) {
        if (from == to) return;
        if (!ALLOWED.getOrDefault(from, Set.of()).contains(to)) {
            throw ApiException.conflict("Invalid booking status transition: " + from + " -> " + to);
        }
    }
}
