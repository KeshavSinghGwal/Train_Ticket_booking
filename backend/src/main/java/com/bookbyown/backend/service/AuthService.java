package com.bookbyown.backend.service;

import com.bookbyown.backend.config.AppProperties;
import com.bookbyown.backend.config.JwtProperties;
import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.entity.*;
import com.bookbyown.backend.exception.ApiException;
import com.bookbyown.backend.repository.*;
import com.bookbyown.backend.security.CurrentUser;
import com.bookbyown.backend.security.JwtService;
import com.bookbyown.backend.security.UserPrincipal;
import com.bookbyown.backend.util.HashUtil;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final RevokedTokenRepository revokedTokenRepository;
    private final LoginAttemptRepository loginAttemptRepository;
    private final DeviceTokenRepository deviceTokenRepository;
    private final OtpService otpService;
    private final JwtService jwtService;
    private final PasswordEncoder encoder;
    private final JwtProperties jwtProperties;
    private final AppProperties appProperties;
    private final UserPreferenceRepository userPreferenceRepository;
    private final SavedJourneyRepository savedJourneyRepository;
    private final FrequentPassengerRepository frequentPassengerRepository;
    private final HttpServletRequest request;

    public AuthService(UserRepository userRepository, RoleRepository roleRepository,
                       RefreshTokenRepository refreshTokenRepository, RevokedTokenRepository revokedTokenRepository,
                       LoginAttemptRepository loginAttemptRepository, DeviceTokenRepository deviceTokenRepository,
                       OtpService otpService, JwtService jwtService, PasswordEncoder encoder,
                       JwtProperties jwtProperties, AppProperties appProperties,
                       UserPreferenceRepository userPreferenceRepository,
                       SavedJourneyRepository savedJourneyRepository,
                       FrequentPassengerRepository frequentPassengerRepository,
                       HttpServletRequest request) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.revokedTokenRepository = revokedTokenRepository;
        this.loginAttemptRepository = loginAttemptRepository;
        this.deviceTokenRepository = deviceTokenRepository;
        this.otpService = otpService;
        this.jwtService = jwtService;
        this.encoder = encoder;
        this.jwtProperties = jwtProperties;
        this.appProperties = appProperties;
        this.userPreferenceRepository = userPreferenceRepository;
        this.savedJourneyRepository = savedJourneyRepository;
        this.frequentPassengerRepository = frequentPassengerRepository;
        this.request = request;
    }

    @Transactional
    public RegistrationResponse register(RegisterRequest request) {
        String email = blankToNull(request.email());
        String mobile = blankToNull(request.mobile());
        if (email == null && mobile == null) throw ApiException.badRequest("Email or mobile is required");
        if (email != null && userRepository.existsByEmailIgnoreCase(email))
            throw ApiException.conflict("Email already registered");
        if (mobile != null && userRepository.existsByMobile(mobile))
            throw ApiException.conflict("Mobile already registered");

        User user = new User();
        user.setEmail(email);
        user.setMobile(mobile);
        user.setFullName(request.fullName().trim());
        user.setPasswordHash(encoder.encode(request.password()));
        user.setVerified(false);
        Role userRole = roleRepository.findByName("ROLE_USER")
                .orElseThrow(() -> ApiException.badRequest("User role is not configured"));
        user.getRoles().add(userRole);
        user = userRepository.save(user);

        String destination = email != null ? email : mobile;
        String devOtp = otpService.issue(destination, "VERIFY");
        return new RegistrationResponse(user.getId(),
                "Registered. Verify using the OTP sent to " + destination, devOtp, false);
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String identity = request.identifier().trim();
        User user = findUserByIdentifier(identity)
                .orElseThrow(() -> ApiException.unauthorized("Invalid credentials"));

        if (user.getAccountLockedUntil() != null && user.getAccountLockedUntil().isAfter(Instant.now()))
            throw ApiException.tooMany("Account temporarily locked due to repeated failed logins");
        if (!user.isEnabled()) throw ApiException.unauthorized("Account is disabled");
        if (!encoder.matches(request.password(), user.getPasswordHash())) {
            recordFailure(identity, user);
            throw ApiException.unauthorized("Invalid credentials");
        }

        loginAttemptRepository.deleteByAttemptedAtBefore(Instant.now().minusSeconds(3600));
        LoginAttempt attempt = new LoginAttempt();
        attempt.setIdentityKey(identity);
        attempt.setSuccessful(true);
        loginAttemptRepository.save(attempt);
        user.setAccountLockedUntil(null);
        userRepository.save(user);
        return buildAuthResponse(user, identity);
    }

    @Transactional
    public AuthResponse refresh(RefreshRequest request) {
        String token = request.refreshToken();
        if (!jwtService.isValid(token, "refresh")) throw ApiException.unauthorized("Invalid refresh token");
        Claims claims = jwtService.parse(token);
        String jtiHash = HashUtil.sha256(claims.getId());
        RefreshToken stored = refreshTokenRepository.findByJtiHash(jtiHash)
                .orElseThrow(() -> ApiException.unauthorized("Refresh token is not recognised"));
        if (stored.isRevoked() || stored.getExpiresAt().isBefore(Instant.now()))
            throw ApiException.unauthorized("Refresh token has expired or was revoked");

        User user = stored.getUser();
        stored.setRevoked(true);
        refreshTokenRepository.save(stored);
        return buildAuthResponse(user, user.getEmail() != null ? user.getEmail() : user.getMobile());
    }

    @Transactional
    public MessageResponse logout() {
        UserPrincipal principal = CurrentUser.get();
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ") && jwtService.isValid(header.substring(7), "access")) {
            revokeJti(jwtService.parse(header.substring(7)).getId());
        }
        refreshTokenRepository.findByUserIdAndRevokedFalseAndExpiresAtAfter(principal.getId(), Instant.now())
                .forEach(rt -> { rt.setRevoked(true); refreshTokenRepository.save(rt); });
        return new MessageResponse("Logged out. All access and refresh tokens for this account are invalidated.");
    }

    @Transactional
    public OtpIssueResponse requestOtp(OtpRequest request) {
        String destination = normaliseDestination(request.destination());
        String purpose = request.purpose() == null ? "VERIFY" : request.purpose();
        if ("VERIFY".equals(purpose) && findUserByIdentifier(destination).isEmpty())
            throw ApiException.notFound("No account found for this email or mobile");
        String devOtp = otpService.issue(destination, purpose);
        return new OtpIssueResponse("OTP generated", devOtp);
    }

    @Transactional
    public MessageResponse verifyOtp(OtpVerifyRequest request) {
        String destination = normaliseDestination(request.destination());
        String purpose = request.purpose() == null ? "VERIFY" : request.purpose();
        otpService.verify(destination, purpose, request.code());
        if ("VERIFY".equals(purpose)) {
            User user = findUserByIdentifier(destination)
                    .orElseThrow(() -> ApiException.notFound("User not found"));
            user.setVerified(true);
            userRepository.save(user);
        }
        return new MessageResponse("OTP verified successfully");
    }

    @Transactional
    public MessageResponse forgotPassword(ForgotPasswordRequest request) {
        String identity = request.identifier().trim();
        Optional<User> user = findUserByIdentifier(identity);
        // Always respond generically to avoid account enumeration.
        user.ifPresent(u -> otpService.issue(u.getEmail() != null ? u.getEmail() : u.getMobile(), "RESET_PASSWORD"));
        return new MessageResponse("If the account exists, a password reset OTP has been generated.");
    }

    @Transactional
    public MessageResponse resetPassword(ResetPasswordRequest request) {
        String identity = request.identifier().trim();
        User user = findUserByIdentifier(identity)
                .orElseThrow(() -> ApiException.notFound("Account not found"));
        String destination = user.getEmail() != null ? user.getEmail() : user.getMobile();
        otpService.verify(destination, "RESET_PASSWORD", request.otp());
        user.setPasswordHash(encoder.encode(request.newPassword()));
        user.setAccountLockedUntil(null);
        userRepository.save(user);
        return new MessageResponse("Password reset. Please log in again.");
    }

    @Transactional
    public MessageResponse changePassword(ChangePasswordRequest request) {
        User user = CurrentUser.get().getUser();
        if (!encoder.matches(request.currentPassword(), user.getPasswordHash()))
            throw ApiException.badRequest("Current password is incorrect");
        user.setPasswordHash(encoder.encode(request.newPassword()));
        userRepository.save(user);
        return new MessageResponse("Password changed");
    }

    @Transactional
    public MessageResponse registerDevice(DeviceTokenRequest request) {
        Long userId = CurrentUser.id();
        deviceTokenRepository.findByUserIdAndToken(userId, request.token()).orElseGet(() -> {
            DeviceToken dt = new DeviceToken();
            dt.setUser(userRepository.getReferenceById(userId));
            dt.setToken(request.token());
            dt.setPlatform(request.platform() == null ? "ANDROID" : request.platform());
            return deviceTokenRepository.save(dt);
        });
        return new MessageResponse("Device registered for notifications");
    }

    @Transactional(readOnly = true)
    public UserProfileResponse profile() {
        User user = CurrentUser.get().getUser();
        return toProfile(user);
    }

    public UserProfileResponse toProfile(User user) {
        var prefs = userPreferenceRepository.findByUserId(user.getId())
                .map(p -> new TravelPreferenceDto(p.getPreferredClass(), p.getSeatPreference(),
                        p.getFavouriteStation() == null ? null : p.getFavouriteStation().getId()))
                .orElse(new TravelPreferenceDto(null, null, null));
        var routes = savedJourneyRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(s -> new SavedRouteDto(s.getId(), s.getFromStation().getId(), s.getFromStation().getCode(),
                        s.getToStation().getId(), s.getToStation().getCode(), s.getClassCode(), s.getSeatPreference()))
                .collect(Collectors.toList());
        var frequent = frequentPassengerRepository.findByUserIdOrderByIdDesc(user.getId()).stream()
                .map(p -> new FrequentPassengerDto(p.getId(), p.getName(), p.getAge(),
                        p.getGender().name(), p.getSeatPreference()))
                .collect(Collectors.toList());
        return new UserProfileResponse(user.getId(), user.getFullName(), user.getEmail(), user.getMobile(),
                user.isVerified(), user.getRoles().stream().map(Role::getName).collect(Collectors.toList()),
                prefs, routes, frequent);
    }

    private AuthResponse buildAuthResponse(User user, String identity) {
        String access = jwtService.generateAccessToken(user);
        String refresh = jwtService.generateRefreshToken(user);
        RefreshToken stored = new RefreshToken();
        stored.setUser(user);
        stored.setJtiHash(HashUtil.sha256(jwtService.parse(refresh).getId()));
        stored.setExpiresAt(Instant.now().plusSeconds(jwtProperties.getRefreshExpirationDays() * 86400));
        refreshTokenRepository.save(stored);
        return new AuthResponse(access, refresh, "Bearer",
                jwtProperties.getAccessExpirationMinutes() * 60, user.getId(), user.getFullName(),
                user.getRoles().stream().map(Role::getName).collect(Collectors.toList()), user.isVerified());
    }

    private void revokeJti(String jti) {
        RevokedToken revoked = new RevokedToken();
        revoked.setJtiHash(HashUtil.sha256(jti));
        revoked.setExpiresAt(Instant.now().plusSeconds(jwtProperties.getAccessExpirationMinutes() * 60));
        revokedTokenRepository.save(revoked);
    }

    private void recordFailure(String identity, User user) {
        LoginAttempt attempt = new LoginAttempt();
        attempt.setIdentityKey(identity);
        loginAttemptRepository.save(attempt);
        long failures = loginAttemptRepository.countByIdentityKeyAndAttemptedAtAfter(
                identity, Instant.now().minusSeconds(900));
        if (failures >= 5) {
            user.setAccountLockedUntil(Instant.now().plusSeconds(900));
            userRepository.save(user);
        }
    }

    private Optional<User> findUserByIdentifier(String identity) {
        Optional<User> byEmail = userRepository.findByEmailIgnoreCase(identity);
        return byEmail.isPresent() ? byEmail : userRepository.findByMobile(identity);
    }

    private String normaliseDestination(String value) {
        String v = value.trim();
        return v.contains("@") ? v.toLowerCase() : v;
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
