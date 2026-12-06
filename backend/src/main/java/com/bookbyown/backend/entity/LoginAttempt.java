package com.bookbyown.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "login_attempts")
@Getter @Setter @NoArgsConstructor
public class LoginAttempt {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "identity_key", nullable = false, length = 160)
    private String identityKey;

    private boolean successful;

    @Column(name = "attempted_at", updatable = false)
    private Instant attemptedAt = Instant.now();
}
