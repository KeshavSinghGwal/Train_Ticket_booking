package com.bookbyown.backend.service;

import com.bookbyown.backend.TestFixtures;
import com.bookbyown.backend.dto.FareBreakdownDto;
import com.bookbyown.backend.dto.RefundQuoteDto;
import com.bookbyown.backend.entity.Booking;
import com.bookbyown.backend.entity.CancellationRule;
import com.bookbyown.backend.entity.Train;
import com.bookbyown.backend.repository.CancellationRuleRepository;
import com.bookbyown.backend.repository.FareRuleRepository;
import com.bookbyown.backend.repository.TrainStopRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class FareServiceTest {
    private final FareRuleRepository fareRules = mock(FareRuleRepository.class);
    private final CancellationRuleRepository cancellationRules = mock(CancellationRuleRepository.class);
    private final TrainStopRepository stops = mock(TrainStopRepository.class);
    private final FareService service = new FareService(fareRules, cancellationRules, stops);

    @Test
    void itemizesBaseFareTaxAndFee() {
        Train train = TestFixtures.train(1L, "12009");
        when(fareRules.findByTrainIdAndClassCode(1L, "3A"))
                .thenReturn(Optional.of(TestFixtures.fareRule("3A", "1.00", "30")));

        FareBreakdownDto fare = service.calculate(train, 100, "3A", 2);

        assertEquals(0, new BigDecimal("200.00").compareTo(fare.baseFare()));
        assertEquals(0, new BigDecimal("10.00").compareTo(fare.tax()));
        assertEquals(0, new BigDecimal("60.00").compareTo(fare.serviceFee()));
        assertEquals(0, new BigDecimal("270.00").compareTo(fare.total()));
    }

    @Test
    void refundUsesConfiguredRuleAndNeverExceedsBookingAmount() {
        Booking booking = TestFixtures.booking(1L, TestFixtures.train(1L, "12009"),
                TestFixtures.user(2L), "PNR1234567");
        CancellationRule rule = new CancellationRule();
        rule.setHoursBeforeDeparture(24);
        rule.setRefundPercent(new BigDecimal("75"));
        rule.setFlatFee(new BigDecimal("20"));
        when(cancellationRules.findFirstByHoursBeforeDepartureLessThanEqualOrderByHoursBeforeDepartureDesc(anyInt()))
                .thenReturn(Optional.of(rule));
        when(stops.findByTrainIdAndStopNumber(1L, 1)).thenReturn(Optional.of(new com.bookbyown.backend.entity.TrainStop() {{
            setDepartureTime(LocalTime.of(23, 59));
        }}));

        RefundQuoteDto quote = service.quoteRefund(booking);

        assertEquals(0, new BigDecimal("317.50").compareTo(quote.estimatedRefund()));
        assertEquals(0, new BigDecimal("75").compareTo(quote.refundPercent()));
    }
}
