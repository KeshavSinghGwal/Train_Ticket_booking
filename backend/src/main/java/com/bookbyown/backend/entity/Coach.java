package com.bookbyown.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "coaches", uniqueConstraints = @UniqueConstraint(columnNames = {"train_id", "coach_number"}))
@Getter @Setter @NoArgsConstructor
public class Coach {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "train_id")
    private Train train;

    @Column(name = "class_code", nullable = false, length = 10)
    private String classCode;

    @Column(name = "coach_number", nullable = false, length = 20)
    private String coachNumber;

    @Column(name = "seat_rows", nullable = false)
    private int seatRows = 6;

    @Column(name = "seats_per_row", nullable = false)
    private int seatsPerRow = 4;

    @Column(name = "position_note", length = 160)
    private String positionNote;
}
