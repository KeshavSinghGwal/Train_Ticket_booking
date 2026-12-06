package com.bookbyown.backend.service;

import com.bookbyown.backend.dto.FareBreakdownDto;
import com.bookbyown.backend.dto.RefundQuoteDto;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.CancellationRuleRepository;
import com.bookbyown.backend.repository.FareRuleRepository;
import com.bookbyown.backend.repository.TrainStopRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

/** All pricing and refund policy decisions live on the backend. */
@Service
public class FareService {
    private final FareRuleRepository fareRules;
    private final CancellationRuleRepository cancellationRules;
    private final TrainStopRepository stops;

    public FareService(FareRuleRepository fareRules, CancellationRuleRepository cancellationRules,
                       TrainStopRepository stops) {
        this.fareRules = fareRules;
        this.cancellationRules = cancellationRules;
        this.stops = stops;
    }

    public FareBreakdownDto calculate(Train train, int distanceKm, String classCode, int passengers) {
        FareRule rule = fareRules.findByTrainIdAndClassCode(train.getId(), classCode)
                .or(() -> fareRules.findByClassCodeAndTrainIdIsNull(classCode))
                .orElseThrow(() -> ApiException.badRequest("No fare configured for class " + classCode));

        BigDecimal base = rule.getBaseFarePerKm()
                .multiply(BigDecimal.valueOf(Math.max(1, distanceKm)))
                .multiply(BigDecimal.valueOf(passengers))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = base.multiply(rule.getTaxPercent())
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal fee = rule.getServiceFee().multiply(BigDecimal.valueOf(passengers));
        BigDecimal total = base.add(tax).add(fee);
        return new FareBreakdownDto(base, tax, fee, total, "INR");
    }

    public FareBreakdownDto calculateForDistance(Train train, int fromStop, int toStop,
                                                  String classCode, int passengers) {
        List<TrainStop> all = stops.findByTrainIdOrderByStopNumberAsc(train.getId());
        int distance = all.stream()
                .filter(s -> s.getStopNumber() >= fromStop && s.getStopNumber() <= toStop)
                .mapToInt(TrainStop::getDistanceKm).max().orElse(0)
                - all.stream()
                .filter(s -> s.getStopNumber() >= fromStop && s.getStopNumber() <= toStop)
                .mapToInt(TrainStop::getDistanceKm).min().orElse(0);
        return calculate(train, distance, classCode, passengers);
    }

    public RefundQuoteDto quoteRefund(Booking booking) {
        LocalDateTime departure = departureDateTime(booking);
        long hours = Duration.between(java.time.Instant.now(),
                departure.atZone(java.time.ZoneId.of("Asia/Kolkata")).toInstant()).toHours();
        CancellationRule rule = cancellationRules
                .findFirstByHoursBeforeDepartureLessThanEqualOrderByHoursBeforeDepartureDesc((int) Math.max(0, hours))
                .orElseGet(() -> cancellationRules.findAllByOrderByHoursBeforeDepartureDesc().stream()
                        .min(Comparator.comparingInt(CancellationRule::getHoursBeforeDeparture))
                        .orElseThrow(() -> ApiException.badRequest("No cancellation rules configured")));

        BigDecimal refund = booking.getTotalAmount().multiply(rule.getRefundPercent())
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP)
                .subtract(rule.getFlatFee()).max(BigDecimal.ZERO)
                .min(booking.getTotalAmount());
        String description = "Cancellation requested " + Math.max(0, hours) + " h before departure: "
                + rule.getRefundPercent() + "% refund, flat fee " + rule.getFlatFee();
        return new RefundQuoteDto(booking.getTotalAmount(), refund, rule.getFlatFee(),
                rule.getRefundPercent(), (int) Math.max(0, hours), description);
    }

    private LocalDateTime departureDateTime(Booking booking) {
        LocalTime time = stops.findByTrainIdAndStopNumber(booking.getTrain().getId(), 1)
                .map(TrainStop::getDepartureTime).orElse(LocalTime.MIDNIGHT);
        return LocalDateTime.of(booking.getJourneyDate(), time);
    }
}
