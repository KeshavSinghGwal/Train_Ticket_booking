package com.bookbyown.backend.service;

import com.bookbyown.backend.TestFixtures;
import com.bookbyown.backend.dto.AlternativeJourney;
import com.bookbyown.backend.dto.DisruptionRequest;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.repository.BookingRepository;
import com.bookbyown.backend.repository.ServiceDisruptionRepository;
import com.bookbyown.backend.security.UserPrincipal;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DisruptionServiceTest {
    @Test
    void reportsDisruptionAndNotifiesAffectedCustomers() {
        ServiceDisruptionRepository disruptions = mock(ServiceDisruptionRepository.class);
        BookingRepository bookings = mock(BookingRepository.class);
        TrainService trainService = mock(TrainService.class);
        NotificationService notifications = mock(NotificationService.class);
        AlternativeJourneyService alternatives = mock(AlternativeJourneyService.class);
        DisruptionService service = new DisruptionService(disruptions, bookings, trainService,
                notifications, alternatives);

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                new UserPrincipal(TestFixtures.user(99L)), null));
        Train train = TestFixtures.train(1L, "12009");
        LocalDate date = LocalDate.now().plusDays(2);
        Booking b1 = TestFixtures.booking(1L, train, TestFixtures.user(2L), "PNR1111111");
        Booking b2 = TestFixtures.booking(2L, train, TestFixtures.user(3L), "PNR2222222");
        when(trainService.findById(1L)).thenReturn(train);
        when(disruptions.save(any(ServiceDisruption.class))).thenAnswer(inv -> {
            ServiceDisruption d = inv.getArgument(0);
            d.setId(1L);
            return d;
        });
        when(bookings.findByStatusAndJourneyDate(BookingStatus.CONFIRMED, date)).thenReturn(List.of(b1));
        when(bookings.findByStatusAndJourneyDate(BookingStatus.WAITLISTED, date)).thenReturn(List.of(b2));
        AlternativeJourney alt = new AlternativeJourney("NDLS", "JP", date, List.of(),
                600, 60, java.math.BigDecimal.valueOf(500), List.of("MUT"), "demo");
        when(alternatives.find("NDLS", "JP", date, "3A", 3)).thenReturn(List.of(alt));

        var response = service.report(new DisruptionRequest(1L, date, DisruptionType.CANCELLATION,
                null, "Demo cancellation"));

        assertEquals(2, response.affectedBookings());
        assertEquals(1, response.alternatives().size());
        verify(trainService).setScheduleStatus(1L, date, ScheduleStatus.CANCELLED, 0);
        verify(notifications, times(2)).notify(any(), eq("Train cancelled"), anyString(),
                eq("TRAIN_CANCELLATION"), any());
    }
}
