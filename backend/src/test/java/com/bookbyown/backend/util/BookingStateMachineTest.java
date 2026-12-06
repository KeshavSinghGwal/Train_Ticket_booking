package com.bookbyown.backend.util;

import com.bookbyown.backend.entity.BookingStatus;
import com.bookbyown.backend.exception.ApiException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BookingStateMachineTest {
    @Test
    void allowsValidTransitions() {
        assertDoesNotThrow(() -> BookingStateMachine.validate(BookingStatus.PENDING, BookingStatus.CONFIRMED));
        assertDoesNotThrow(() -> BookingStateMachine.validate(BookingStatus.WAITLISTED, BookingStatus.CONFIRMED));
        assertDoesNotThrow(() -> BookingStateMachine.validate(BookingStatus.CONFIRMED, BookingStatus.CANCELLED));
    }

    @Test
    void rejectsInvalidTransition() {
        ApiException ex = assertThrows(ApiException.class,
                () -> BookingStateMachine.validate(BookingStatus.CANCELLED, BookingStatus.CONFIRMED));
        assertEquals(409, ex.getStatus().value());
        assertTrue(ex.getMessage().contains("Invalid booking status transition"));
    }

    @Test
    void idempotentSameStateIsAllowed() {
        assertDoesNotThrow(() -> BookingStateMachine.validate(BookingStatus.CONFIRMED, BookingStatus.CONFIRMED));
    }
}
