package com.bookbyown.backend.service;

import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class TrainService {
    private static final List<String> CLASSES = List.of("SL", "3A", "2A");
    private static final String DISCLAIMER =
            "DEMONSTRATION ONLY: schedules, fares, PNRs and tickets are simulated and are not valid for actual railway travel.";

    private final TrainRepository trains;
    private final TrainStopRepository stops;
    private final TrainScheduleRepository schedules;
    private final CoachRepository coaches;
    private final StationService stationService;
    private final FareService fareService;
    private final SeatAllocationService seatAllocation;

    public TrainService(TrainRepository trains, TrainStopRepository stops, TrainScheduleRepository schedules,
                        CoachRepository coaches, StationService stationService, FareService fareService,
                        SeatAllocationService seatAllocation) {
        this.trains = trains;
        this.stops = stops;
        this.schedules = schedules;
        this.coaches = coaches;
        this.stationService = stationService;
        this.fareService = fareService;
        this.seatAllocation = seatAllocation;
    }

    public Page<TrainSearchResult> search(String fromCode, String toCode, LocalDate date, String classCode,
                                          String sortBy, String sortDir, int page, int size) {
        Station from = stationService.requireByCode(fromCode);
        Station to = stationService.requireByCode(toCode);
        if (from.getId().equals(to.getId())) throw ApiException.badRequest("Source and destination must differ");
        if (date.isBefore(LocalDate.now())) throw ApiException.badRequest("Journey date cannot be in the past");

        List<TrainSearchResult> results = new ArrayList<>();
        for (Train train : trains.findActiveTrainsServingBoth(from.getId(), to.getId())) {
            List<TrainStop> ordered = stops.findByTrainIdOrderByStopNumberAsc(train.getId());
            Optional<TrainStop> fromStop = ordered.stream().filter(s -> s.getStation().getId().equals(from.getId())).findFirst();
            Optional<TrainStop> toStop = ordered.stream().filter(s -> s.getStation().getId().equals(to.getId())).findFirst();
            if (fromStop.isEmpty() || toStop.isEmpty()
                    || fromStop.get().getStopNumber() >= toStop.get().getStopNumber()) continue;

            TrainSchedule schedule = schedules.findByTrainIdAndJourneyDate(train.getId(), date).orElse(null);
            if (schedule != null && schedule.getStatus() == ScheduleStatus.CANCELLED) continue;

            List<AvailableClassDto> classes = availableClasses(train, date,
                    fromStop.get().getStopNumber(), toStop.get().getStopNumber(),
                    toStop.get().getDistanceKm() - fromStop.get().getDistanceKm(), classCode);
            if (classes.isEmpty()) continue;

            LocalTime departure = fromStop.get().getDepartureTime();
            LocalTime arrival = toStop.get().getArrivalTime() != null
                    ? toStop.get().getArrivalTime() : toStop.get().getDepartureTime();
            long duration = java.time.Duration.between(departure, arrival).toMinutes();
            if (duration <= 0) duration += 24 * 60;
            BigDecimal minFare = classes.stream().map(AvailableClassDto::farePerPassenger)
                    .min(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);

            results.add(new TrainSearchResult(train.getId(), train.getNumber(), train.getName(),
                    from.getCode(), to.getCode(), departure, arrival, duration,
                    toStop.get().getDistanceKm() - fromStop.get().getDistanceKm(), classes, minFare,
                    schedule == null ? "ON_TIME" : schedule.getStatus().name(),
                    schedule == null ? 0 : schedule.getDelayMinutes()));
        }

        Comparator<TrainSearchResult> comparator = switch (sortBy == null ? "departure" : sortBy) {
            case "arrival" -> Comparator.comparing(TrainSearchResult::arrival);
            case "duration" -> Comparator.comparingLong(TrainSearchResult::durationMinutes);
            case "price" -> Comparator.comparing(TrainSearchResult::minFare);
            default -> Comparator.comparing(TrainSearchResult::departure);
        };
        if ("desc".equalsIgnoreCase(sortDir)) comparator = comparator.reversed();
        results.sort(comparator.thenComparing(TrainSearchResult::trainNumber));

        int fromIndex = Math.min(page * size, results.size());
        int toIndex = Math.min(fromIndex + size, results.size());
        Pageable pageable = PageRequest.of(page, size);
        return new PageImpl<>(new ArrayList<>(results.subList(fromIndex, toIndex)), pageable, results.size());
    }

    public TrainDetailsResponse details(Long trainId, LocalDate date, String fromCode, String toCode) {
        Train train = trains.findById(trainId).orElseThrow(() -> ApiException.notFound("Train not found"));
        List<StopDto> stopDtos = stops.findByTrainIdOrderByStopNumberAsc(trainId).stream()
                .map(s -> new StopDto(s.getStopNumber(), s.getStation().getCode(), s.getStation().getName(),
                        s.getArrivalTime(), s.getDepartureTime(), s.getDistanceKm(), s.getHaltMinutes()))
                .collect(Collectors.toList());

        int fromStop = 1, toStop = stopDtos.isEmpty() ? 1 : stopDtos.get(stopDtos.size() - 1).stopNumber();
        int distance = stopDtos.isEmpty() ? 0 : stopDtos.get(stopDtos.size() - 1).distanceKm();
        if (fromCode != null && toCode != null) {
            Station from = stationService.requireByCode(fromCode);
            Station to = stationService.requireByCode(toCode);
            StopDto fs = stopDtos.stream().filter(s -> s.stationCode().equalsIgnoreCase(from.getCode())).findFirst().orElse(null);
            StopDto ts = stopDtos.stream().filter(s -> s.stationCode().equalsIgnoreCase(to.getCode())).findFirst().orElse(null);
            if (fs == null || ts == null || fs.stopNumber() >= ts.stopNumber())
                throw ApiException.badRequest("This train does not connect the selected stations in that order");
            fromStop = fs.stopNumber(); toStop = ts.stopNumber();
            distance = ts.distanceKm() - fs.distanceKm();
        }
        LocalDate journeyDate = date == null ? LocalDate.now().plusDays(1) : date;
        return new TrainDetailsResponse(train.getId(), train.getNumber(), train.getName(), train.getTrainType(),
                stopDtos, availableClasses(train, journeyDate, fromStop, toStop, distance, null), DISCLAIMER);
    }

    public SeatMapResponse seatMap(Long trainId, LocalDate date, String fromCode, String toCode, String classCode) {
        Train train = trains.findById(trainId).orElseThrow(() -> ApiException.notFound("Train not found"));
        StopDto from = stopDto(trainId, fromCode);
        StopDto to = stopDto(trainId, toCode);
        if (from.stopNumber() >= to.stopNumber())
            throw ApiException.badRequest("Source station must occur before destination");
        return seatAllocation.seatMap(train, date, fromCode, toCode, from.stopNumber(), to.stopNumber(), classCode);
    }

    public StopDto stopDto(Long trainId, String code) {
        Station station = stationService.requireByCode(code);
        TrainStop stop = stops.findByTrainIdAndStationId(trainId, station.getId())
                .orElseThrow(() -> ApiException.badRequest("Train " + trainId + " does not stop at " + code));
        return new StopDto(stop.getStopNumber(), station.getCode(), station.getName(), stop.getArrivalTime(),
                stop.getDepartureTime(), stop.getDistanceKm(), stop.getHaltMinutes());
    }

    private List<AvailableClassDto> availableClasses(Train train, LocalDate date, int fromStop, int toStop,
                                                       int distance, String requestedClass) {
        List<AvailableClassDto> result = new ArrayList<>();
        for (String classCode : CLASSES) {
            if (requestedClass != null && !requestedClass.isBlank() && !requestedClass.equals(classCode)) continue;
            List<Coach> classCoaches = coaches.findByTrainIdAndClassCodeOrderByCoachNumberAsc(train.getId(), classCode);
            if (classCoaches.isEmpty()) continue;
            int available = seatAllocation.availableCount(train.getId(), date, fromStop, toStop, classCode);
            FareBreakdownDto fare = fareService.calculate(train, distance, classCode, 1);
            result.add(new AvailableClassDto(classCode, available, fare.total(),
                    classCoaches.get(0).getPositionNote()));
        }
        return result;
    }

    public record ScheduleInfo(String status, int delayMinutes) {}

    public ScheduleInfo scheduleStatus(Long trainId, LocalDate date) {
        return schedules.findByTrainIdAndJourneyDate(trainId, date)
                .map(s -> new ScheduleInfo(s.getStatus().name(), s.getDelayMinutes()))
                .orElse(new ScheduleInfo("ON_TIME", 0));
    }

    @Transactional(readOnly = true)
    public Train findById(Long id) {
        return trains.findById(id).orElseThrow(() -> ApiException.notFound("Train not found"));
    }

    @Transactional
    public Train save(Train train) { return trains.save(train); }

    @Transactional
    public void delete(Long id) {
        if (!trains.existsById(id)) throw ApiException.notFound("Train not found");
        trains.deleteById(id);
    }

    @Transactional
    public void setScheduleStatus(Long trainId, LocalDate date, ScheduleStatus status, int delayMinutes) {
        TrainSchedule schedule = schedules.findByTrainIdAndJourneyDate(trainId, date).orElseGet(() -> {
            TrainSchedule s = new TrainSchedule();
            s.setTrain(trains.getReferenceById(trainId));
            s.setJourneyDate(date);
            return s;
        });
        schedule.setStatus(status);
        schedule.setDelayMinutes(delayMinutes);
        schedules.save(schedule);
    }
}
