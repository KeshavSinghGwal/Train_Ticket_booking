package com.bookbyown.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "cancellation_rules", uniqueConstraints = @UniqueConstraint(columnNames = "hours_before_departure"))
@Getter @Setter @NoArgsConstructor
public class CancellationRule {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "hours_before_departure", nullable = false)
    private int hoursBeforeDeparture;

    @Column(name = "refund_percent", nullable = false, precision = 6, scale = 2)
    private BigDecimal refundPercent;

    @Column(name = "flat_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal flatFee = BigDecimal.ZERO;
}
