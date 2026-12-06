package com.bookbyown.backend.service;

import com.bookbyown.backend.dto.AlternativeJourney;
import com.bookbyown.backend.dto.DisruptionRequest;
import com.bookbyown.backend.dto.DisruptionResponse;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.*;
import com.bookbyown.backend.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Administrator-reported delays/cancellations, customer notification and recovery options. */
@Service
public class DisruptionService {
    private final ServiceDisruptionRepository disruptions;
    private final BookingRepository bookings;
    private final TrainService trainService;
    private final NotificationService notifications;
    private final AlternativeJourneyService alternatives;

    public DisruptionService(ServiceDisruptionRepository disruptions, BookingRepository bookings,
                             TrainService trainService, NotificationService notifications,
                             AlternativeJourneyService alternatives) {
        this.disruptions = disruptions;
        this.bookings = bookings;
        this.trainService = trainService;
        this.notifications = notifications;
        this.alternatives = alternatives;
    }

    @Transactional
    public DisruptionResponse report(DisruptionRequest request) {
        Train train = trainService.findById(request.trainId());
        ServiceDisruption disruption = new ServiceDisruption();
        disruption.setTrain(train);
        disruption.setJourneyDate(request.journeyDate());
        disruption.setDisruptionType(request.type());
        disruption.setDelayMinutes(request.delayMinutes() == null ? 0 : request.delayMinutes());
        disruption.setReason(request.reason());
        disruption.setReportedBy(CurrentUser.get().getUser());
        disruption = disruptions.save(disruption);

        trainService.setScheduleStatus(train.getId(), request.journeyDate(),
                request.type() == DisruptionType.CANCELLATION
                        ? ScheduleStatus.CANCELLED : ScheduleStatus.DELAYED,
                disruption.getDelayMinutes());

        List<Booking> affected = bookings.findByStatusAndJourneyDate(BookingStatus.CONFIRMED, request.journeyDate())
                .stream().filter(b -> b.getTrain().getId().equals(train.getId())).collect(Collectors.toList());
        affected.addAll(bookings.findByStatusAndJourneyDate(BookingStatus.WAITLISTED, request.journeyDate())
                .stream().filter(b -> b.getTrain().getId().equals(train.getId())).collect(Collectors.toList()));

        String title = request.type() == DisruptionType.CANCELLATION
                ? "Train cancelled" : "Train delayed by " + disruption.getDelayMinutes() + " minutes";
        for (Booking booking : affected) {
            notifications.notify(booking.getUser(), title,
                    "Train " + train.getNumber() + " on " + request.journeyDate()
                            + " for booking " + booking.getPnr() + ". " + (request.reason() == null ? "" : request.reason()),
                    request.type() == DisruptionType.CANCELLATION ? "TRAIN_CANCELLATION" : "TRAIN_DELAY",
                    Map.of("pnr", booking.getPnr(), "train", train.getNumber(), "date", request.journeyDate().toString()));
        }

        List<AlternativeJourney> options = List.of();
        if (!affected.isEmpty()) {
            Booking sample = affected.get(0);
            options = alternatives.find(sample.getFromStation().getCode(), sample.getToStation().getCode(),
                    request.journeyDate(), sample.getTravelClass(), 3);
        }
        return new DisruptionResponse(disruption.getId(), train.getId(), train.getNumber(),
                disruption.getJourneyDate(), disruption.getDisruptionType().name(),
                disruption.getDelayMinutes(), disruption.getReason(), affected.size(), options);
    }

    @Transactional(readOnly = true)
    public List<DisruptionResponse> history(Long trainId, LocalDate from, LocalDate to) {
        return disruptions.findAll().stream()
                .filter(d -> trainId == null || d.getTrain().getId().equals(trainId))
                .filter(d -> from == null || !d.getJourneyDate().isBefore(from))
                .filter(d -> to == null || !d.getJourneyDate().isAfter(to))
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .map(d -> new DisruptionResponse(d.getId(), d.getTrain().getId(), d.getTrain().getNumber(),
                        d.getJourneyDate(), d.getDisruptionType().name(), d.getDelayMinutes(), d.getReason(),
                        0, List.of()))
                .collect(Collectors.toList());
    }
}
