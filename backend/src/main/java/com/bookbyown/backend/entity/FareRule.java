package com.bookbyown.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "fare_rules", uniqueConstraints = @UniqueConstraint(columnNames = {"train_id", "class_code"}))
@Getter @Setter @NoArgsConstructor
public class FareRule {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "train_id")
    private Train train;

    @Column(name = "class_code", nullable = false, length = 10)
    private String classCode;

    @Column(name = "base_fare_per_km", nullable = false, precision = 10, scale = 2)
    private BigDecimal baseFarePerKm;

    @Column(name = "tax_percent", nullable = false, precision = 6, scale = 2)
    private BigDecimal taxPercent = BigDecimal.valueOf(5);

    @Column(name = "service_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal serviceFee = BigDecimal.valueOf(20);
}
