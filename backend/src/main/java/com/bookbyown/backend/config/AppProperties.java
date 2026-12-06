package com.bookbyown.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private List<String> corsOrigins = List.of("*");
    private int otpExpiryMinutes = 5;
    private int otpMaxAttempts = 5;
    private int seatHoldMinutes = 10;
    private long seatHoldSweepMs = 30_000;
    private int minConnectionBufferMinutes = 45;
    private int journeyReminderHours = 24;
    private boolean demoMode = true;
    private boolean firebaseEnabled = false;
    private String firebaseCredentialsFile = "firebase-service-account.json";

    public List<String> getCorsOrigins() { return corsOrigins; }
    public void setCorsOrigins(List<String> corsOrigins) { this.corsOrigins = corsOrigins; }
    public int getOtpExpiryMinutes() { return otpExpiryMinutes; }
    public void setOtpExpiryMinutes(int v) { this.otpExpiryMinutes = v; }
    public int getOtpMaxAttempts() { return otpMaxAttempts; }
    public void setOtpMaxAttempts(int v) { this.otpMaxAttempts = v; }
    public int getSeatHoldMinutes() { return seatHoldMinutes; }
    public void setSeatHoldMinutes(int v) { this.seatHoldMinutes = v; }
    public long getSeatHoldSweepMs() { return seatHoldSweepMs; }
    public void setSeatHoldSweepMs(long v) { this.seatHoldSweepMs = v; }
    public int getMinConnectionBufferMinutes() { return minConnectionBufferMinutes; }
    public void setMinConnectionBufferMinutes(int v) { this.minConnectionBufferMinutes = v; }
    public int getJourneyReminderHours() { return journeyReminderHours; }
    public void setJourneyReminderHours(int v) { this.journeyReminderHours = v; }
    public boolean isDemoMode() { return demoMode; }
    public void setDemoMode(boolean v) { this.demoMode = v; }
    public boolean isFirebaseEnabled() { return firebaseEnabled; }
    public void setFirebaseEnabled(boolean v) { this.firebaseEnabled = v; }
    public String getFirebaseCredentialsFile() { return firebaseCredentialsFile; }
    public void setFirebaseCredentialsFile(String v) { this.firebaseCredentialsFile = v; }
}
