package com.bookbyown.backend.service;

import com.bookbyown.backend.config.JwtProperties;
import com.bookbyown.backend.dto.QrTicketResponse;
import com.bookbyown.backend.dto.QrVerificationResponse;
import com.bookbyown.backend.entity.Booking;
import com.bookbyown.backend.entity.BookingPassenger;
import com.bookbyown.backend.entity.BookingStatus;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.BookingRepository;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.qrcode.QRCodeWriter;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Tamper-resistant demonstration ticket: a signed JWT rendered as a QR code.
 * Clearly marked as non-valid for actual railway travel.
 */
@Service
public class QrTicketService {
    private static final String DISCLAIMER =
            "DEMONSTRATION TICKET - NOT VALID FOR ACTUAL RAILWAY TRAVEL OR IRCTC RESERVATION.";
    private final SecretKey key;
    private final BookingRepository bookings;

    public QrTicketService(JwtProperties properties, BookingRepository bookings) {
        this.key = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
        this.bookings = bookings;
    }

    @Transactional(readOnly = true)
    public QrTicketResponse issue(Booking detachedBooking) {
        // Re-load inside this transaction so lazy passenger data is available.
        Booking booking = bookings.findById(detachedBooking.getId())
                .orElseThrow(() -> ApiException.notFound("Booking not found"));
        if (booking.getStatus() != BookingStatus.CONFIRMED)
            throw ApiException.conflict("QR ticket is available only after payment confirmation");

        List<String> passengers = booking.getPassengers().stream()
                .map(p -> p.getName() + " / " + p.getCoachNumber() + "-" + p.getSeatNumber())
                .collect(Collectors.toList());
        Instant now = Instant.now();
        String token = Jwts.builder()
                .subject(booking.getPnr())
                .claim("train", booking.getTrain().getNumber())
                .claim("date", booking.getJourneyDate().toString())
                .claim("from", booking.getFromStation().getCode())
                .claim("to", booking.getToStation().getCode())
                .claim("passengers", passengers)
                .claim("demo", true)
                .claim("disclaimer", DISCLAIMER)
                .issuedAt(Date.from(now))
                .expiration(Date.from(booking.getJourneyDate().plusDays(2).atStartOfDay(
                        java.time.ZoneId.of("Asia/Kolkata")).toInstant()))
                .signWith(key)
                .compact();

        return new QrTicketResponse(booking.getPnr(), token, encodeQr(token),
                booking.getTrain().getNumber(), booking.getJourneyDate(), passengers, true, DISCLAIMER);
    }

    public QrVerificationResponse verify(String payload) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(payload).getPayload();
            String pnr = claims.getSubject();
            Booking booking = bookings.findByPnr(pnr)
                    .orElseThrow(() -> ApiException.notFound("Booking not found"));
            if (booking.getStatus() != BookingStatus.CONFIRMED)
                return new QrVerificationResponse(false, pnr, booking.getStatus().name(),
                        "Signature is valid but this booking is not confirmed");
            return new QrVerificationResponse(true, pnr, booking.getStatus().name(),
                    "Authentic demonstration ticket. Not valid for actual railway travel.");
        } catch (JwtException | IllegalArgumentException e) {
            return new QrVerificationResponse(false, null, null, "Invalid or tampered ticket payload");
        }
    }

    private String encodeQr(String content) {
        try {
            var matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 360, 360);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            throw new IllegalStateException("Unable to render QR ticket", e);
        }
    }
}
