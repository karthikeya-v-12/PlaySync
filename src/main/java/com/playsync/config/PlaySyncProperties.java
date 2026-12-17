package com.playsync.config;

import jakarta.annotation.PostConstruct;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "playsync")
public class PlaySyncProperties {

    private final Jwt jwt = new Jwt();
    private final Booking booking = new Booking();
    private final Scheduler scheduler = new Scheduler();

    @PostConstruct
    public void validate() {
        String secret = jwt.getSecret();
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException("JWT_SECRET must be configured and non-blank.");
        }
        int byteLength = secret.getBytes(StandardCharsets.UTF_8).length;
        if (byteLength < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET must be at least 32 bytes for HS256 signing, but was " + byteLength + " bytes.");
        }
    }

    public Jwt getJwt() {
        return jwt;
    }

    public Booking getBooking() {
        return booking;
    }

    public Scheduler getScheduler() {
        return scheduler;
    }

    public static class Jwt {
        private String secret;
        private long expirationSeconds = 86400;
        private String issuer = "playsync-api";

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public long getExpirationSeconds() {
            return expirationSeconds;
        }

        public void setExpirationSeconds(long expirationSeconds) {
            this.expirationSeconds = expirationSeconds;
        }

        public String getIssuer() {
            return issuer;
        }

        public void setIssuer(String issuer) {
            this.issuer = issuer;
        }
    }

    public static class Booking {
        private int defaultHoldMinutes = 5;
        private int waitlistOfferMinutes = 10;

        public int getDefaultHoldMinutes() {
            return defaultHoldMinutes;
        }

        public void setDefaultHoldMinutes(int defaultHoldMinutes) {
            this.defaultHoldMinutes = defaultHoldMinutes;
        }

        public int getWaitlistOfferMinutes() {
            return waitlistOfferMinutes;
        }

        public void setWaitlistOfferMinutes(int waitlistOfferMinutes) {
            this.waitlistOfferMinutes = waitlistOfferMinutes;
        }
    }

    public static class Scheduler {
        private long expiryIntervalMs = 15000;
        private long waitlistIntervalMs = 10000;

        public long getExpiryIntervalMs() {
            return expiryIntervalMs;
        }

        public void setExpiryIntervalMs(long expiryIntervalMs) {
            this.expiryIntervalMs = expiryIntervalMs;
        }

        public long getWaitlistIntervalMs() {
            return waitlistIntervalMs;
        }

        public void setWaitlistIntervalMs(long waitlistIntervalMs) {
            this.waitlistIntervalMs = waitlistIntervalMs;
        }
    }
}
