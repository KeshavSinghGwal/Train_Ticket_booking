package com.bookbyown.backend.security;

import com.bookbyown.backend.TestFixtures;
import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.entity.Booking;
import com.bookbyown.backend.entity.Role;
import com.bookbyown.backend.entity.User;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.*;
import com.bookbyown.backend.service.BookingService;
import com.bookbyown.backend.service.FareService;
import com.bookbyown.backend.service.SeatAllocationService;
import com.bookbyown.backend.service.StationService;
import com.bookbyown.backend.service.TrainService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Verifies role-based and ownership checks used by protected booking endpoints. */
class BookingAuthorizationTest {
    private final BookingRepository bookings = mock(BookingRepository.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final TrainService trainService = mock(TrainService.class);
    private final StationService stationService = mock(StationService.class);
    private final FareService fareService = mock(FareService.class);
    private final SeatAllocationService seatAllocation = mock(SeatAllocationService.class);
    private final BookingService service = new BookingService(bookings, payments, trainService,
            stationService, fareService, seatAllocation, new AppProperties());

    @AfterEach
    void clear() { SecurityContextHolder.clearContext(); }

    @Test
    void ownerCanReadOwnBooking() {
        User owner = TestFixtures.user(2L);
        authenticate(owner);
        Booking booking = TestFixtures.booking(5L, TestFixtures.train(1L, "12009"), owner, "PNR1234567");
        when(bookings.findById(5L)).thenReturn(Optional.of(booking));

        assertDoesNotThrow(() -> service.byId(5L));
    }

    @Test
    void otherUserCannotReadBooking() {
        authenticate(TestFixtures.user(3L));
        Booking booking = TestFixtures.booking(5L, TestFixtures.train(1L, "12009"),
                TestFixtures.user(2L), "PNR1234567");
        when(bookings.findById(5L)).thenReturn(Optional.of(booking));

        ApiException ex = assertThrows(ApiException.class, () -> service.byId(5L));
        assertEquals(403, ex.getStatus().value());
    }

    @Test
    void adminCanReadAnyBooking() {
        User admin = TestFixtures.user(9L);
        admin.getRoles().add(new Role("ROLE_ADMIN"));
        authenticate(admin);
        Booking booking = TestFixtures.booking(5L, TestFixtures.train(1L, "12009"),
                TestFixtures.user(2L), "PNR1234567");
        when(bookings.findById(5L)).thenReturn(Optional.of(booking));

        assertDoesNotThrow(() -> service.byId(5L));
    }

    @Test
    void principalExposesAuthoritiesFromRoles() {
        User admin = TestFixtures.user(9L);
        admin.getRoles().add(new Role("ROLE_ADMIN"));
        UserPrincipal principal = new UserPrincipal(admin);
        assertTrue(principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
    }

    private void authenticate(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(new UserPrincipal(user), null));
    }
}
