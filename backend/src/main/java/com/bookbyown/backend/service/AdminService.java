package com.bookbyown.backend.service;

import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AdminService {
    private final UserRepository users;
    private final TrainRepository trains;
    private final StationRepository stations;
    private final TrainStopRepository stops;
    private final CoachRepository coaches;
    private final SeatRepository seats;
    private final BookingRepository bookings;
    private final PaymentRepository payments;
    private final RefundRepository refunds;
    private final WaitlistEntryRepository waitlist;
    private final FareRuleRepository fareRules;
    private final CancellationRuleRepository cancellationRules;
    private final StationService stationService;

    public AdminService(UserRepository users, TrainRepository trains, StationRepository stations,
                        TrainStopRepository stops, CoachRepository coaches, SeatRepository seats,
                        BookingRepository bookings, PaymentRepository payments, RefundRepository refunds,
                        WaitlistEntryRepository waitlist, FareRuleRepository fareRules,
                        CancellationRuleRepository cancellationRules, StationService stationService) {
        this.users = users;
        this.trains = trains;
        this.stations = stations;
        this.stops = stops;
        this.coaches = coaches;
        this.seats = seats;
        this.bookings = bookings;
        this.payments = payments;
        this.refunds = refunds;
        this.waitlist = waitlist;
        this.fareRules = fareRules;
        this.cancellationRules = cancellationRules;
        this.stationService = stationService;
    }

    @Transactional(readOnly = true)
    public AdminStatsDto stats() {
        return new AdminStatsDto(
                users.count(), trains.count(), stations.count(), bookings.count(),
                bookings.countByStatus(BookingStatus.CONFIRMED),
                bookings.countByStatus(BookingStatus.WAITLISTED),
                bookings.countByStatus(BookingStatus.CANCELLED),
                payments.countByStatus(PaymentStatus.CAPTURED),
                bookings.sumTotalByStatus(BookingStatus.CONFIRMED),
                refunds.findAll().stream().filter(r -> r.getStatus() == RefundStatus.PROCESSED).count(),
                refunds.findAll().stream().filter(r -> r.getStatus() == RefundStatus.PROCESSED)
                        .map(Refund::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
                waitlist.findAll().stream()
                        .filter(w -> w.getStatus() == WaitlistStatus.ACTIVE).count()
        );
    }

    @Transactional
    public TrainAdminDto upsertTrain(Long id, TrainUpsertRequest request) {
        Train train = id == null ? new Train()
                : trains.findById(id).orElseThrow(() -> ApiException.notFound("Train not found"));
        Long currentId = train.getId();
        if (trains.findByNumber(request.number()).filter(t -> !t.getId().equals(currentId)).isPresent())
            throw ApiException.conflict("Train number already exists");
        train.setNumber(request.number());
        train.setName(request.name());
        train.setTrainType(request.trainType() == null ? "EXPRESS" : request.trainType());
        train.setActive(request.active());
        train = trains.save(train);
        if (request.stops() != null && !request.stops().isEmpty()) {
            stops.findByTrainIdOrderByStopNumberAsc(train.getId()).forEach(stops::delete);
            for (StopUpsertRequest s : request.stops()) {
                TrainStop stop = new TrainStop();
                stop.setTrain(train);
                stop.setStation(stationService.requireByCode(s.stationCode()));
                stop.setStopNumber(s.stopNumber());
                stop.setArrivalTime(s.arrival());
                stop.setDepartureTime(s.departure());
                stop.setDistanceKm(s.distanceKm() == null ? 0 : s.distanceKm());
                stop.setHaltMinutes(s.haltMinutes() == null ? 0 : s.haltMinutes());
                stops.save(stop);
            }
        }
        return toTrainDto(train);
    }

    @Transactional
    public void deleteTrain(Long id) {
        Train train = trains.findById(id).orElseThrow(() -> ApiException.notFound("Train not found"));
        try { trains.delete(train); }
        catch (Exception e) { throw ApiException.conflict("Train is referenced by bookings and cannot be deleted"); }
    }

    @Transactional
    public CoachDto upsertCoach(CoachUpsertRequest request) {
        Train train = trains.findById(request.trainId())
                .orElseThrow(() -> ApiException.notFound("Train not found"));
        coaches.findByTrainIdAndCoachNumber(train.getId(), request.coachNumber()).ifPresent(existing -> {
            throw ApiException.conflict("Coach number already exists for this train");
        });
        Coach coach = new Coach();
        coach.setTrain(train);
        coach.setClassCode(request.classCode());
        coach.setCoachNumber(request.coachNumber());
        coach.setSeatRows(request.seatRows() == null ? 6 : request.seatRows());
        coach.setSeatsPerRow(request.seatsPerRow() == null ? 4 : request.seatsPerRow());
        coach.setPositionNote(request.positionNote());
        coach = coaches.save(coach);
        if (request.generateSeats()) {
            int total = coach.getSeatRows() * coach.getSeatsPerRow();
            for (int i = 1; i <= total; i++) {
                int pos = (i - 1) % coach.getSeatsPerRow();
                Seat seat = new Seat();
                seat.setCoach(coach);
                seat.setSeatNumber(String.valueOf(i));
                seat.setSeatType(pos == 0 || pos == coach.getSeatsPerRow() - 1
                        ? SeatType.WINDOW : SeatType.AISLE);
                seats.save(seat);
            }
        }
        return toCoachDto(coach);
    }

    @Transactional(readOnly = true)
    public List<AdminUserDto> users() {
        return users.findAll().stream().map(u -> new AdminUserDto(u.getId(), u.getEmail(), u.getMobile(),
                u.getFullName(), u.isVerified(), u.isEnabled(),
                u.getRoles().stream().map(Role::getName).collect(Collectors.toList())))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<PaymentAdminDto> payments() {
        return payments.findAll().stream().map(p -> new PaymentAdminDto(p.getId(), p.getBooking().getPnr(),
                p.getRazorpayOrderId(), p.getRazorpayPaymentId(), p.getAmount(), p.getStatus().name(),
                p.getFailureReason(), p.getCreatedAt())).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<RefundAdminDto> refunds() {
        return refunds.findAll().stream().map(r -> new RefundAdminDto(r.getId(), r.getBooking().getPnr(),
                r.getAmount(), r.getStatus().name(), r.getRazorpayRefundId(), r.getReason(), r.getCreatedAt()))
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<WaitlistAdminDto> waitlist() {
        return waitlist.findAll().stream().map(w -> new WaitlistAdminDto(w.getId(), w.getBooking().getPnr(),
                w.getTrain().getNumber(), w.getJourneyDate(), w.getClassCode(), w.getQueuePosition(),
                w.getStatus().name())).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<FareRuleDto> fareRules() {
        return fareRules.findAll().stream().map(this::toFareRuleDto).collect(Collectors.toList());
    }

    @Transactional
    public FareRuleDto upsertFareRule(FareRuleRequest request) {
        FareRule rule = request.trainId() == null
                ? fareRules.findByClassCodeAndTrainIdIsNull(request.classCode()).orElse(new FareRule())
                : fareRules.findByTrainIdAndClassCode(request.trainId(), request.classCode()).orElseGet(() -> {
                    FareRule r = new FareRule();
                    r.setTrain(trains.getReferenceById(request.trainId()));
                    return r;
                });
        rule.setClassCode(request.classCode());
        rule.setBaseFarePerKm(request.baseFarePerKm());
        rule.setTaxPercent(request.taxPercent() == null ? BigDecimal.valueOf(5) : request.taxPercent());
        rule.setServiceFee(request.serviceFee() == null ? BigDecimal.valueOf(20) : request.serviceFee());
        return toFareRuleDto(fareRules.save(rule));
    }

    @Transactional
    public CancellationRuleDto upsertCancellationRule(CancellationRuleRequest request) {
        CancellationRule rule = cancellationRules
                .findFirstByHoursBeforeDepartureLessThanEqualOrderByHoursBeforeDepartureDesc(request.hoursBeforeDeparture())
                .filter(r -> r.getHoursBeforeDeparture() == request.hoursBeforeDeparture())
                .orElse(new CancellationRule());
        rule.setHoursBeforeDeparture(request.hoursBeforeDeparture());
        rule.setRefundPercent(request.refundPercent());
        rule.setFlatFee(request.flatFee() == null ? BigDecimal.ZERO : request.flatFee());
        CancellationRule saved = cancellationRules.save(rule);
        return new CancellationRuleDto(saved.getId(), saved.getHoursBeforeDeparture(),
                saved.getRefundPercent(), saved.getFlatFee());
    }

    @Transactional(readOnly = true)
    public List<CancellationRuleDto> cancellationRules() {
        return cancellationRules.findAll().stream()
                .map(r -> new CancellationRuleDto(r.getId(), r.getHoursBeforeDeparture(),
                        r.getRefundPercent(), r.getFlatFee())).collect(Collectors.toList());
    }

    private TrainAdminDto toTrainDto(Train t) {
        List<StopDto> stopDtos = stops.findByTrainIdOrderByStopNumberAsc(t.getId()).stream()
                .map(s -> new StopDto(s.getStopNumber(), s.getStation().getCode(), s.getStation().getName(),
                        s.getArrivalTime(), s.getDepartureTime(), s.getDistanceKm(), s.getHaltMinutes()))
                .collect(Collectors.toList());
        return new TrainAdminDto(t.getId(), t.getNumber(), t.getName(), t.getTrainType(), t.isActive(), stopDtos);
    }

    private CoachDto toCoachDto(Coach c) {
        return new CoachDto(c.getId(), c.getTrain().getId(), c.getClassCode(), c.getCoachNumber(),
                c.getSeatRows(), c.getSeatsPerRow(), c.getPositionNote());
    }

    private FareRuleDto toFareRuleDto(FareRule r) {
        return new FareRuleDto(r.getId(), r.getTrain() == null ? null : r.getTrain().getId(),
                r.getTrain() == null ? null : r.getTrain().getNumber(), r.getClassCode(),
                r.getBaseFarePerKm(), r.getTaxPercent(), r.getServiceFee());
    }
}
