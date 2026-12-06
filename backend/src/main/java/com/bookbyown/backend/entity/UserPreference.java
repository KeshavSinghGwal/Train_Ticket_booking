package com.bookbyown.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "user_preferences")
@Getter @Setter @NoArgsConstructor
public class UserPreference {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Column(name = "preferred_class", length = 10)
    private String preferredClass;

    @Column(name = "seat_preference", length = 20)
    private String seatPreference;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "favourite_station_id")
    private Station favouriteStation;

    @Column(name = "updated_at")
    private Instant updatedAt = Instant.now();
}
