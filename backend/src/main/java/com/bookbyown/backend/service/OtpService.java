package com.bookbyown.backend.service;

import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.entity.OtpCode;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.OtpCodeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;

/** OTP values are only ever persisted as BCrypt hashes. */
@Service
public class OtpService {
    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private final OtpCodeRepository repository;
    private final PasswordEncoder encoder;
    private final AppProperties properties;
    private final SecureRandom random = new SecureRandom();

    public OtpService(OtpCodeRepository repository, PasswordEncoder encoder, AppProperties properties) {
        this.repository = repository;
        this.encoder = encoder;
        this.properties = properties;
    }

    /** Returns the plain OTP only in demo mode so the app can be exercised end to end. */
    public String issue(String destination, String purpose) {
        repository.findTopByDestinationAndPurposeAndConsumedFalseOrderByCreatedAtDesc(destination, purpose)
                .ifPresent(old -> { old.setConsumed(true); repository.save(old); });

        String code = String.format("%06d", random.nextInt(1_000_000));
        OtpCode otp = new OtpCode();
        otp.setDestination(destination);
        otp.setPurpose(purpose);
        otp.setCodeHash(encoder.encode(code));
        otp.setExpiresAt(Instant.now().plusSeconds(properties.getOtpExpiryMinutes() * 60L));
        otp.setAttempts(0);
        otp.setConsumed(false);
        repository.save(otp);

        log.info("[DEMO] OTP for {} purpose {}: {}", destination, purpose, code);
        return properties.isDemoMode() ? code : null;
    }

    public void verify(String destination, String purpose, String code) {
        OtpCode otp = repository
                .findTopByDestinationAndPurposeAndConsumedFalseOrderByCreatedAtDesc(destination, purpose)
                .orElseThrow(() -> ApiException.badRequest("No active OTP found. Please request a new one."));

        if (otp.getExpiresAt().isBefore(Instant.now())) throw ApiException.badRequest("OTP has expired");
        if (otp.getAttempts() >= properties.getOtpMaxAttempts())
            throw ApiException.tooMany("Too many OTP attempts. Request a new OTP.");

        otp.setAttempts(otp.getAttempts() + 1);
        if (!encoder.matches(code, otp.getCodeHash())) {
            repository.save(otp);
            throw ApiException.badRequest("Incorrect OTP");
        }
        otp.setConsumed(true);
        repository.save(otp);
    }
}
