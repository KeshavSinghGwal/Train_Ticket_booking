package com.bookbyown.backend.service;

import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.entity.OtpCode;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.OtpCodeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OtpServiceTest {
    private OtpCodeRepository repository;
    private PasswordEncoder encoder;
    private AppProperties properties;
    private OtpService service;

    @BeforeEach
    void setUp() {
        repository = mock(OtpCodeRepository.class);
        encoder = new BCryptPasswordEncoder();
        properties = new AppProperties();
        service = new OtpService(repository, encoder, properties);
    }

    @Test
    void storesOnlyHashedOtp() {
        String otp = service.issue("user@test.com", "VERIFY");
        assertNotNull(otp);
        assertEquals(6, otp.length());

        ArgumentCaptor<OtpCode> captor = ArgumentCaptor.forClass(OtpCode.class);
        verify(repository).save(captor.capture());
        OtpCode stored = captor.getValue();
        assertNotEquals(otp, stored.getCodeHash());
        assertTrue(encoder.matches(otp, stored.getCodeHash()));
    }

    @Test
    void verifiesAndConsumesValidOtp() {
        String otp = "123456";
        OtpCode stored = otp(otp, Instant.now().plusSeconds(300), 0, false);
        when(repository.findTopByDestinationAndPurposeAndConsumedFalseOrderByCreatedAtDesc("d", "VERIFY"))
                .thenReturn(Optional.of(stored));

        service.verify("d", "VERIFY", otp);

        assertTrue(stored.isConsumed());
        verify(repository, atLeastOnce()).save(stored);
    }

    @Test
    void rejectsExpiredOtp() {
        OtpCode stored = otp("123456", Instant.now().minusSeconds(1), 0, false);
        when(repository.findTopByDestinationAndPurposeAndConsumedFalseOrderByCreatedAtDesc("d", "VERIFY"))
                .thenReturn(Optional.of(stored));
        ApiException ex = assertThrows(ApiException.class, () -> service.verify("d", "VERIFY", "123456"));
        assertTrue(ex.getMessage().contains("expired"));
    }

    @Test
    void rejectsOtpAfterMaxAttempts() {
        OtpCode stored = otp("123456", Instant.now().plusSeconds(300), properties.getOtpMaxAttempts(), false);
        when(repository.findTopByDestinationAndPurposeAndConsumedFalseOrderByCreatedAtDesc("d", "VERIFY"))
                .thenReturn(Optional.of(stored));
        ApiException ex = assertThrows(ApiException.class, () -> service.verify("d", "VERIFY", "123456"));
        assertEquals(429, ex.getStatus().value());
    }

    @Test
    void wrongOtpIncrementsAttemptCounter() {
        OtpCode stored = otp("123456", Instant.now().plusSeconds(300), 0, false);
        when(repository.findTopByDestinationAndPurposeAndConsumedFalseOrderByCreatedAtDesc("d", "VERIFY"))
                .thenReturn(Optional.of(stored));
        assertThrows(ApiException.class, () -> service.verify("d", "VERIFY", "999999"));
        assertEquals(1, stored.getAttempts());
        assertFalse(stored.isConsumed());
    }

    private OtpCode otp(String code, Instant expiry, int attempts, boolean consumed) {
        OtpCode otp = new OtpCode();
        otp.setDestination("d");
        otp.setPurpose("VERIFY");
        otp.setCodeHash(encoder.encode(code));
        otp.setExpiresAt(expiry);
        otp.setAttempts(attempts);
        otp.setConsumed(consumed);
        return otp;
    }
}
