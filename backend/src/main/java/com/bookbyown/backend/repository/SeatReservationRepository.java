package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.ReservationStatus;
import com.bookbyown.backend.entity.SeatReservation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface SeatReservationRepository extends JpaRepository<SeatReservation, Long> {

    @Query("select r from SeatReservation r where r.journeyDate = :date " +
           "and r.status in :statuses and r.seat.id in :seatIds " +
           "and r.boardingStopNo < :toStop and r.deboardingStopNo > :fromStop")
    List<SeatReservation> findOverlapping(@Param("date") LocalDate date,
                                          @Param("statuses") Collection<ReservationStatus> statuses,
                                          @Param("seatIds") Collection<Long> seatIds,
                                          @Param("fromStop") int fromStop,
                                          @Param("toStop") int toStop);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from SeatReservation r where r.journeyDate = :date " +
           "and r.status in :statuses and r.seat.id in :seatIds " +
           "and r.boardingStopNo < :toStop and r.deboardingStopNo > :fromStop")
    List<SeatReservation> findOverlappingForUpdate(@Param("date") LocalDate date,
                                                   @Param("statuses") Collection<ReservationStatus> statuses,
                                                   @Param("seatIds") Collection<Long> seatIds,
                                                   @Param("fromStop") int fromStop,
                                                   @Param("toStop") int toStop);

    List<SeatReservation> findByBookingId(Long bookingId);
    List<SeatReservation> findByStatusAndExpiresAtBefore(ReservationStatus status, Instant cutoff);
    boolean existsBySeatIdAndJourneyDateAndStatusAndBoardingStopNoLessThanAndDeboardingStopNoGreaterThan(
            Long seatId, LocalDate date, ReservationStatus status, int fromStop, int toStop);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Seat s where s.id in :ids")
    List<com.bookbyown.backend.entity.Seat> lockSeats(@Param("ids") Collection<Long> ids);
}
