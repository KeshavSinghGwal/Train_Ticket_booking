package com.bookbyown.backend.service;

import com.bookbyown.backend.TestFixtures;
import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.config.JwtProperties;
import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.entity.Role;
import com.bookbyown.backend.entity.User;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.*;
import com.bookbyown.backend.security.JwtService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthServiceTest {
    private UserRepository users;
    private RoleRepository roles;
    private RefreshTokenRepository refreshTokens;
    private RevokedTokenRepository revokedTokens;
    private LoginAttemptRepository attempts;
    private DeviceTokenRepository devices;
    private OtpService otp;
    private JwtService jwt;
    private PasswordEncoder encoder;
    private AuthService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        roles = mock(RoleRepository.class);
        refreshTokens = mock(RefreshTokenRepository.class);
        revokedTokens = mock(RevokedTokenRepository.class);
        attempts = mock(LoginAttemptRepository.class);
        devices = mock(DeviceTokenRepository.class);
        otp = mock(OtpService.class);
        jwt = mock(JwtService.class);
        encoder = new BCryptPasswordEncoder();
        service = new AuthService(users, roles, refreshTokens, revokedTokens, attempts, devices,
                otp, jwt, encoder, new JwtProperties(), new AppProperties(),
                mock(UserPreferenceRepository.class), mock(SavedJourneyRepository.class),
                mock(FrequentPassengerRepository.class), mock(HttpServletRequest.class));
    }

    @Test
    void registerHashesPasswordAndIssuesOtp() {
        when(users.existsByEmailIgnoreCase("a@b.com")).thenReturn(false);
        when(roles.findByName("ROLE_USER")).thenReturn(Optional.of(new Role("ROLE_USER")));
        when(users.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });
        when(otp.issue("a@b.com", "VERIFY")).thenReturn("123456");

        RegistrationResponse response = service.register(
                new RegisterRequest("Amit", "a@b.com", null, "Password@123"));

        assertEquals(1L, response.userId());
        assertEquals("123456", response.devOtp());
        assertFalse(response.verified());
        org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(users).save(captor.capture());
        assertNotEquals("Password@123", captor.getValue().getPasswordHash());
        assertTrue(encoder.matches("Password@123", captor.getValue().getPasswordHash()));
    }

    @Test
    void rejectsDuplicateEmail() {
        when(users.existsByEmailIgnoreCase("a@b.com")).thenReturn(true);
        ApiException ex = assertThrows(ApiException.class, () -> service.register(
                new RegisterRequest("Amit", "a@b.com", null, "Password@123")));
        assertEquals(409, ex.getStatus().value());
    }

    @Test
    void loginReturnsTokensForValidCredentials() {
        User user = TestFixtures.user(7L);
        user.setPasswordHash(encoder.encode("Password@123"));
        when(users.findByEmailIgnoreCase("user7@test.com")).thenReturn(Optional.of(user));
        when(jwt.generateAccessToken(user)).thenReturn("access-token");
        when(jwt.generateRefreshToken(user)).thenReturn("refresh-token");
        Claims claims = mock(Claims.class);
        when(claims.getId()).thenReturn("jti-123");
        when(jwt.parse("refresh-token")).thenReturn(claims);

        AuthResponse response = service.login(new LoginRequest("user7@test.com", "Password@123"));

        assertEquals("access-token", response.accessToken());
        assertEquals("refresh-token", response.refreshToken());
        assertTrue(response.roles().contains("ROLE_USER") || response.roles().isEmpty());
        verify(refreshTokens).save(any());
    }

    @Test
    void loginRejectsBadPasswordAndRecordsFailure() {
        User user = TestFixtures.user(7L);
        when(users.findByEmailIgnoreCase("user7@test.com")).thenReturn(Optional.of(user));
        when(attempts.countByIdentityKeyAndAttemptedAtAfter(anyString(), any())).thenReturn(1L);

        ApiException ex = assertThrows(ApiException.class,
                () -> service.login(new LoginRequest("user7@test.com", "wrong-password")));
        assertEquals(401, ex.getStatus().value());
        verify(attempts).save(any());
    }

    @Test
    void loginLocksAccountAfterRepeatedFailures() {
        User user = TestFixtures.user(7L);
        when(users.findByEmailIgnoreCase("user7@test.com")).thenReturn(Optional.of(user));
        when(attempts.countByIdentityKeyAndAttemptedAtAfter(anyString(), any())).thenReturn(6L);

        assertThrows(ApiException.class,
                () -> service.login(new LoginRequest("user7@test.com", "wrong-password")));
        assertNotNull(user.getAccountLockedUntil());
    }
}
