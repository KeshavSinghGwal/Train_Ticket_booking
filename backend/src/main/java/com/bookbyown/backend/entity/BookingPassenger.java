package com.bookbyown.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "booking_passengers")
@Getter @Setter @NoArgsConstructor
public class BookingPassenger {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id")
    private Booking booking;

    @Column(nullable = false, length = 120)
    private String name;

    private int age;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Gender gender;

    @Column(name = "seat_preference", length = 20)
    private String seatPreference;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "seat_id")
    private Seat seat;

    @Column(name = "seat_number", length = 10)
    private String seatNumber;

    @Column(name = "coach_number", length = 20)
    private String coachNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PassengerStatus status = PassengerStatus.PENDING;
}
