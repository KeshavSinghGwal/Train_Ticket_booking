package com.bookbyown.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "saved_journeys", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "from_station_id", "to_station_id"}))
@Getter @Setter @NoArgsConstructor
public class SavedJourney {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "from_station_id")
    private Station fromStation;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "to_station_id")
    private Station toStation;

    @Column(name = "class_code", length = 10)
    private String classCode;

    @Column(name = "seat_preference", length = 20)
    private String seatPreference;

    @Column(name = "is_favourite", nullable = false)
    private boolean isFavourite = true;

    @Column(name = "created_at", updatable = false)
    private Instant createdAt = Instant.now();
}
