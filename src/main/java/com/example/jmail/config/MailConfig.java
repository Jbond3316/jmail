package com.example.jmail.config;

import java.time.Duration;
import java.util.Objects;

public final class MailConfig {
    private final String smtpHost;
    private final int smtpPort;
    private final String smtpUsername;
    private final String smtpPassword;
    private final String fromAddress;
    private final String fromName;
    private final boolean smtpAuth;
    private final boolean startTlsEnabled;
    private final boolean sslEnabled;
    private final Duration connectionTimeout;
    private final Duration readTimeout;
    private final Duration writeTimeout;
    private final boolean requireToken;
    private final String adminToken;

    public MailConfig(
            String smtpHost,
            int smtpPort,
            String smtpUsername,
            String smtpPassword,
            String fromAddress,
            String fromName,
            boolean smtpAuth,
            boolean startTlsEnabled,
            boolean sslEnabled,
            Duration connectionTimeout,
            Duration readTimeout,
            Duration writeTimeout,
            boolean requireToken,
            String adminToken
    ) {
        this.smtpHost = requireText(smtpHost, "SMTP host is required");
        if (smtpPort < 1 || smtpPort > 65_535) {
            throw new IllegalArgumentException("SMTP port must be between 1 and 65535");
        }
        this.smtpPort = smtpPort;
        this.smtpUsername = trimToNull(smtpUsername);
        this.smtpPassword = trimToNull(smtpPassword);
        this.fromAddress = requireText(fromAddress, "From address is required");
        this.fromName = trimToDefault(fromName, "JMail");
        this.smtpAuth = smtpAuth;
        this.startTlsEnabled = startTlsEnabled;
        this.sslEnabled = sslEnabled;
        this.connectionTimeout = requirePositive(connectionTimeout, "Connection timeout");
        this.readTimeout = requirePositive(readTimeout, "Read timeout");
        this.writeTimeout = requirePositive(writeTimeout, "Write timeout");
        this.requireToken = requireToken;
        this.adminToken = trimToNull(adminToken);

        if (smtpAuth && (this.smtpUsername == null || this.smtpPassword == null)) {
            throw new IllegalArgumentException("SMTP username and password are required when SMTP auth is enabled");
        }
        if (requireToken && this.adminToken == null) {
            throw new IllegalArgumentException("MAIL_ADMIN_TOKEN is required unless MAIL_REQUIRE_TOKEN=false");
        }
    }

    public String smtpHost() {
        return smtpHost;
    }

    public int smtpPort() {
        return smtpPort;
    }

    public String smtpUsername() {
        return smtpUsername;
    }

    public String smtpPassword() {
        return smtpPassword;
    }

    public String fromAddress() {
        return fromAddress;
    }

    public String fromName() {
        return fromName;
    }

    public boolean smtpAuth() {
        return smtpAuth;
    }

    public boolean startTlsEnabled() {
        return startTlsEnabled;
    }

    public boolean sslEnabled() {
        return sslEnabled;
    }

    public Duration connectionTimeout() {
        return connectionTimeout;
    }

    public Duration readTimeout() {
        return readTimeout;
    }

    public Duration writeTimeout() {
        return writeTimeout;
    }

    public boolean requireToken() {
        return requireToken;
    }

    public String adminToken() {
        return adminToken;
    }

    public boolean tokenMatches(String candidate) {
        return !requireToken || constantTimeEquals(adminToken, trimToNull(candidate));
    }

    private static String requireText(String value, String message) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new IllegalArgumentException(message);
        }
        return trimmed;
    }

    private static String trimToDefault(String value, String defaultValue) {
        String trimmed = trimToNull(value);
        return trimmed == null ? defaultValue : trimmed;
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static Duration requirePositive(Duration value, String label) {
        Duration duration = Objects.requireNonNull(value, label + " is required");
        if (duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException(label + " must be positive");
        }
        return duration;
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) {
            return false;
        }
        int result = expected.length() ^ actual.length();
        int maxLength = Math.max(expected.length(), actual.length());
        for (int i = 0; i < maxLength; i++) {
            char left = i < expected.length() ? expected.charAt(i) : 0;
            char right = i < actual.length() ? actual.charAt(i) : 0;
            result |= left ^ right;
        }
        return result == 0;
    }
}
