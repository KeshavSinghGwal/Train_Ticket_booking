package com.bookbyown.backend.scheduler;

import com.bookbyown.backend.entity.Booking;
import com.bookbyown.backend.entity.BookingStatus;
import com.bookbyown.backend.repository.BookingRepository;
import com.bookbyown.backend.service.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.Map;

/** Hourly upcoming-journey reminders (configured window, default 24 hours before travel). */
@Component
public class JourneyReminderJob {
    private static final Logger log = LoggerFactory.getLogger(JourneyReminderJob.class);
    private final BookingRepository bookings;
    private final NotificationService notifications;

    public JourneyReminderJob(BookingRepository bookings, NotificationService notifications) {
        this.bookings = bookings;
        this.notifications = notifications;
    }

    @Scheduled(cron = "0 0 * * * *")
    public void sendReminders() {
        for (Booking booking : bookings.findByStatusAndJourneyDate(
                BookingStatus.CONFIRMED, LocalDate.now().plusDays(1))) {
            notifications.notify(booking.getUser(), "Upcoming journey tomorrow",
                    "Your journey " + booking.getTrain().getNumber() + " (PNR " + booking.getPnr()
                            + ") departs tomorrow. Check in from the Journey Companion.",
                    "JOURNEY_REMINDER", Map.of("pnr", booking.getPnr()));
            log.info("Journey reminder queued for {}", booking.getPnr());
        }
    }
}
