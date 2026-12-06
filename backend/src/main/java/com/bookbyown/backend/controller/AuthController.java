package com.bookbyown.backend.controller;

import com.bookbyown.backend.dto.*;
import com.bookbyown.backend.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Registration, login, OTP, tokens and device registration")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) { this.authService = authService; }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new customer and issue a verification OTP")
    public RegistrationResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    @Operation(summary = "Login with email or mobile and password")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Rotate a refresh token into a new access/refresh pair")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/logout")
    @Operation(summary = "Invalidate access and refresh tokens")
    public MessageResponse logout() { return authService.logout(); }

    @PostMapping("/otp/request")
    @Operation(summary = "Request an OTP for verification or password reset")
    public OtpIssueResponse requestOtp(@Valid @RequestBody OtpRequest request) {
        return authService.requestOtp(request);
    }

    @PostMapping("/otp/verify")
    @Operation(summary = "Verify an OTP (never stored in plain text)")
    public MessageResponse verifyOtp(@Valid @RequestBody OtpVerifyRequest request) {
        return authService.verifyOtp(request);
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Start password reset")
    public MessageResponse forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        return authService.forgotPassword(request);
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Complete password reset with OTP")
    public MessageResponse resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        return authService.resetPassword(request);
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change password for the logged-in user")
    public MessageResponse changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        return authService.changePassword(request);
    }

    @PostMapping("/devices")
    @Operation(summary = "Register a device token for Firebase push notifications")
    public MessageResponse registerDevice(@Valid @RequestBody DeviceTokenRequest request) {
        return authService.registerDevice(request);
    }

    @GetMapping("/me")
    @Operation(summary = "Current user profile")
    public UserProfileResponse me() { return authService.profile(); }
}
