package com.bookbyown.backend.service;

import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.entity.Station;
import com.bookbyown.backend.entity.Train;
import com.bookbyown.backend.entity.TrainStop;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.TrainRepository;
import com.bookbyown.backend.repository.TrainStopRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Builds connecting journeys over the demonstration train graph. Connections
 * that do not satisfy the configured minimum transfer buffer are discarded.
 */
@Service
public class AlternativeJourneyService {
    private static final String DISCLAIMER =
            "DEMONSTRATION ONLY: connecting journeys use simulated schedules and are not valid for actual railway travel.";

    private final TrainRepository trains;
    private final TrainStopRepository stops;
    private final FareService fareService;
    private final AppProperties properties;
    private final StationService stationService;

    public AlternativeJourneyService(TrainRepository trains, TrainStopRepository stops, FareService fareService,
                                     AppProperties properties, StationService stationService) {
        this.trains = trains;
        this.stops = stops;
        this.fareService = fareService;
        this.properties = properties;
        this.stationService = stationService;
    }

    public List<AlternativeJourney> find(String fromCode, String toCode, LocalDate date,
                                         String classCode, int maxResults) {
        Station from = stationService.requireByCode(fromCode);
        Station to = stationService.requireByCode(toCode);
        if (from.getId().equals(to.getId())) throw ApiException.badRequest("Source and destination must differ");
        String clazz = classCode == null || classCode.isBlank() ? "SL" : classCode;

        List<Leg> legs = buildLegs(clazz);
        List<Path> paths = new ArrayList<>();
        dfs(from.getCode(), to.getCode(), legs, new ArrayList<>(), new HashSet<>(),
                Integer.MIN_VALUE, 3, paths);

        return paths.stream()
                .filter(p -> p.legs.size() >= 2)
                .sorted(Comparator.comparingLong((Path p) -> p.duration)
                        .thenComparing(p -> p.fare))
                .limit(maxResults)
                .map(p -> toJourney(p, from.getCode(), to.getCode(), date))
                .collect(Collectors.toList());
    }

    private void dfs(String current, String destination, List<Leg> legs, List<Leg> path,
                     Set<Long> usedTrains, int arrivalAtCurrent, int depth, List<Path> results) {
        if (depth == 0 || path.size() >= 3) return;
        for (Leg leg : legs) {
            if (usedTrains.contains(leg.trainId) || !leg.from.equals(current)) continue;
            int wait = arrivalAtCurrent == Integer.MIN_VALUE
                    ? 0 : minutesBetween(arrivalAtCurrent, leg.departureMinutes);
            // The buffer applies only to transfers, not to the first leg.
            if (arrivalAtCurrent != Integer.MIN_VALUE
                    && wait < properties.getMinConnectionBufferMinutes()) continue;

            List<Leg> nextPath = new ArrayList<>(path);
            nextPath.add(leg);
            Set<Long> nextUsed = new HashSet<>(usedTrains);
            nextUsed.add(leg.trainId);

            if (leg.to.equals(destination)) {
                if (nextPath.size() >= 2) {
                    int departure = nextPath.get(0).departureMinutes;
                    int arrival = minutesAfterDeparture(departure, leg.arrivalMinutes);
                    long duration = arrival - departure;
                    long waits = 0;
                    BigDecimal fare = BigDecimal.ZERO;
                    for (int i = 0; i < nextPath.size(); i++) {
                        fare = fare.add(nextPath.get(i).fare);
                        if (i > 0) waits += minutesBetween(nextPath.get(i - 1).arrivalMinutes,
                                nextPath.get(i).departureMinutes);
                    }
                    results.add(new Path(nextPath, duration, waits, fare));
                }
                continue;
            }
            dfs(leg.to, destination, legs, nextPath, nextUsed, leg.arrivalMinutes, depth - 1, results);
        }
    }

    private List<Leg> buildLegs(String classCode) {
        List<Leg> legs = new ArrayList<>();
        for (Train train : trains.findAll()) {
            if (!train.isActive()) continue;
            List<TrainStop> ordered = stops.findByTrainIdOrderByStopNumberAsc(train.getId());
            for (int i = 0; i < ordered.size(); i++) {
                for (int j = i + 1; j < ordered.size(); j++) {
                    TrainStop a = ordered.get(i), b = ordered.get(j);
                    LocalTime dep = a.getDepartureTime();
                    LocalTime arr = b.getArrivalTime() != null ? b.getArrivalTime() : b.getDepartureTime();
                    int distance = b.getDistanceKm() - a.getDistanceKm();
                    BigDecimal fare = fareService.calculate(train, distance, classCode, 1).total();
                    legs.add(new Leg(train.getId(), train.getNumber(), train.getName(),
                            a.getStation().getCode(), b.getStation().getCode(),
                            toMinutes(dep), toMinutes(arr), distance, fare));
                }
            }
        }
        return legs;
    }

    /** Minutes from an arrival time to the next departure, allowing an overnight transfer. */
    private int minutesBetween(int arrival, int departure) {
        int wait = departure - arrival;
        return wait < 0 ? wait + 1440 : wait;
    }

    private int minutesAfterDeparture(int departure, int arrival) {
        return arrival < departure ? arrival + 1440 : arrival;
    }

    private int toMinutes(LocalTime time) { return time.getHour() * 60 + time.getMinute(); }

    private AlternativeJourney toJourney(Path path, String from, String to, LocalDate date) {
        List<AlternativeLeg> dtoLegs = path.legs.stream()
                .map(l -> new AlternativeLeg(l.trainNumber, l.trainName, l.from, l.to,
                        LocalTime.of(l.departureMinutes / 60, l.departureMinutes % 60),
                        LocalTime.of(l.arrivalMinutes / 60, l.arrivalMinutes % 60),
                        l.distanceKm, l.fare))
                .collect(Collectors.toList());
        List<String> transfers = path.legs.stream().map(l -> l.to).limit(path.legs.size() - 1L).toList();
        return new AlternativeJourney(from, to, date, dtoLegs, path.duration, path.transferWait,
                path.legs.stream().map(l -> l.fare).reduce(BigDecimal.ZERO, BigDecimal::add),
                transfers, DISCLAIMER);
    }

    private record Leg(Long trainId, String trainNumber, String trainName, String from, String to,
                       int departureMinutes, int arrivalMinutes, int distanceKm, BigDecimal fare) {}
    private record Path(List<Leg> legs, long duration, long transferWait, BigDecimal fare) {}
}
