package com.bookbyown.backend.service;

import com.bookbyown.backend.TestFixtures;
import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.entity.Station;
import com.bookbyown.backend.entity.Train;
import com.bookbyown.backend.entity.TrainStop;
import com.bookbyown.backend.repository.TrainRepository;
import com.bookbyown.backend.repository.TrainStopRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AlternativeJourneyServiceTest {
    private final TrainRepository trains = mock(TrainRepository.class);
    private final TrainStopRepository stops = mock(TrainStopRepository.class);
    private final FareService fareService = mock(FareService.class);
    private final StationService stationService = mock(StationService.class);
    private final AppProperties properties = new AppProperties(); // 45 minute buffer
    private final AlternativeJourneyService service = new AlternativeJourneyService(
            trains, stops, fareService, properties, stationService);

    @Test
    void findsConnectionThatSatisfiesMinimumBuffer() {
        setUpNetwork(50);

        var results = service.find("NDLS", "JP", java.time.LocalDate.now().plusDays(1), "SL", 5);

        assertEquals(1, results.size());
        assertEquals(2, results.get(0).legs().size());
        assertEquals(50, results.get(0).transferWaitMinutes());
        assertEquals("AGC", results.get(0).transferStations().get(0));
    }

    @Test
    void rejectsConnectionShorterThanBuffer() {
        setUpNetwork(20);

        var results = service.find("NDLS", "JP", java.time.LocalDate.now().plusDays(1), "SL", 5);

        assertTrue(results.isEmpty());
    }

    private void setUpNetwork(int transferMinutes) {
        Station ndls = TestFixtures.station(1L, "NDLS");
        Station agc = TestFixtures.station(2L, "AGC");
        Station jp = TestFixtures.station(3L, "JP");
        when(stationService.requireByCode("NDLS")).thenReturn(ndls);
        when(stationService.requireByCode("JP")).thenReturn(jp);

        Train first = TestFixtures.train(1L, "12009");
        Train feeder = TestFixtures.train(9L, "12413");
        when(trains.findAll()).thenReturn(List.of(first, feeder));

        when(stops.findByTrainIdOrderByStopNumberAsc(1L)).thenReturn(List.of(
                stop(first, ndls, 1, LocalTime.of(6, 30), 0),
                stop(first, agc, 2, LocalTime.of(9, 20), 195)));
        when(stops.findByTrainIdOrderByStopNumberAsc(9L)).thenReturn(List.of(
                stop(feeder, agc, 1, LocalTime.of(9, 20).plusMinutes(transferMinutes), 0),
                stop(feeder, jp, 2, LocalTime.of(12, 30), 280)));
        when(fareService.calculate(any(), anyInt(), anyString(), anyInt()))
                .thenReturn(new com.bookbyown.backend.dto.FareBreakdownDto(
                        java.math.BigDecimal.TEN, java.math.BigDecimal.ONE,
                        java.math.BigDecimal.valueOf(20), java.math.BigDecimal.valueOf(31), "INR"));
    }

    private TrainStop stop(Train train, Station station, int number, LocalTime departure, int distance) {
        TrainStop s = new TrainStop();
        s.setTrain(train);
        s.setStation(station);
        s.setStopNumber(number);
        s.setArrivalTime(number == 1 ? null : departure);
        s.setDepartureTime(departure);
        s.setDistanceKm(distance);
        return s;
    }
}
