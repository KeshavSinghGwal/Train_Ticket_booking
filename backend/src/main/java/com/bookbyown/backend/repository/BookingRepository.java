package com.bookbyown.backend.repository;

import com.bookbyown.backend.entity.Booking;
import com.bookbyown.backend.entity.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    Optional<Booking> findByPnr(String pnr);
    Optional<Booking> findByIdempotencyKey(String key);
    Page<Booking> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
    Page<Booking> findAllByOrderByCreatedAtDesc(Pageable pageable);
    List<Booking> findByStatusAndJourneyDate(BookingStatus status, LocalDate date);

    @Query("select count(b) from Booking b where b.status = :status")
    long countByStatus(@Param("status") BookingStatus status);

    @Query("select coalesce(sum(b.totalAmount), 0) from Booking b where b.status = :status")
    BigDecimal sumTotalByStatus(@Param("status") BookingStatus status);

    @Query("select count(b) from Booking b where b.journeyDate >= :from")
    long countFromDate(@Param("from") LocalDate from);
}
