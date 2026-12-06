package com.bookbyown.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "seat_reservations")
@Getter @Setter @NoArgsConstructor
public class SeatReservation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "seat_id")
    private Seat seat;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "booking_id")
    private Booking booking;

    @Column(name = "journey_date", nullable = false)
    private LocalDate journeyDate;

    @Column(name = "boarding_stop_no", nullable = false)
    private int boardingStopNo;

    @Column(name = "deboarding_stop_no", nullable = false)
    private int deboardingStopNo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "boarding_station_id")
    private Station boardingStation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "deboarding_station_id")
    private Station deboardingStation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ReservationStatus status = ReservationStatus.HOLD;

    @Column(name = "hold_reference", length = 64)
    private String holdReference;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt = Instant.now();

    public boolean overlaps(int otherFrom, int otherTo) {
        return boardingStopNo < otherTo && otherFrom < deboardingStopNo;
    }
}
