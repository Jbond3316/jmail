package com.example.jmail.config;

import jakarta.servlet.ServletContext;

import java.time.Duration;
import java.util.Map;

public final class MailConfigLoader {
    private static final int DEFAULT_SMTP_PORT = 587;
    private static final long DEFAULT_TIMEOUT_MILLIS = 10_000L;

    private MailConfigLoader() {
    }

    public static MailConfig fromEnvironment() {
        return from(System.getenv(), name -> null);
    }

    public static MailConfig fromServletContext(ServletContext servletContext) {
        return from(System.getenv(), servletContext::getInitParameter);
    }

    public static MailConfig from(Map<String, String> environment) {
        return from(environment, name -> null);
    }

    static MailConfig from(Map<String, String> environment, ContextParameterLookup contextParameters) {
        String username = firstValue(environment, contextParameters, "mail.smtp.username", "MAIL_SMTP_USERNAME", "MAIL_SMTP_USER");
        boolean smtpAuth = parseBoolean(
                firstValue(environment, contextParameters, "mail.smtp.auth", "MAIL_SMTP_AUTH"),
                username != null && !username.isBlank()
        );
        long defaultTimeout = parseLong(
                firstValue(environment, contextParameters, "mail.smtp.timeoutMillis", "MAIL_SMTP_TIMEOUT_MS"),
                DEFAULT_TIMEOUT_MILLIS,
                "SMTP timeout"
        );

        return new MailConfig(
                required(firstValue(environment, contextParameters, "mail.smtp.host", "MAIL_SMTP_HOST"), "MAIL_SMTP_HOST"),
                parsePort(firstValue(environment, contextParameters, "mail.smtp.port", "MAIL_SMTP_PORT"), DEFAULT_SMTP_PORT),
                username,
                firstValue(environment, contextParameters, "mail.smtp.password", "MAIL_SMTP_PASSWORD"),
                required(firstValue(environment, contextParameters, "mail.from.address", "MAIL_FROM_ADDRESS", "MAIL_FROM"), "MAIL_FROM_ADDRESS"),
                firstValue(environment, contextParameters, "mail.from.name", "MAIL_FROM_NAME"),
                smtpAuth,
                parseBoolean(firstValue(environment, contextParameters, "mail.smtp.starttls.enable", "MAIL_SMTP_STARTTLS"), true),
                parseBoolean(firstValue(environment, contextParameters, "mail.smtp.ssl.enable", "MAIL_SMTP_SSL"), false),
                Duration.ofMillis(parseLong(
                        firstValue(environment, contextParameters, "mail.smtp.connectionTimeoutMillis", "MAIL_SMTP_CONNECTION_TIMEOUT_MS"),
                        defaultTimeout,
                        "SMTP connection timeout"
                )),
                Duration.ofMillis(defaultTimeout),
                Duration.ofMillis(parseLong(
                        firstValue(environment, contextParameters, "mail.smtp.writeTimeoutMillis", "MAIL_SMTP_WRITE_TIMEOUT_MS"),
                        defaultTimeout,
                        "SMTP write timeout"
                )),
                parseBoolean(firstValue(environment, contextParameters, "mail.requireToken", "MAIL_REQUIRE_TOKEN"), true),
                firstValue(environment, contextParameters, "mail.admin.token", "MAIL_ADMIN_TOKEN")
        );
    }

    private static String firstValue(Map<String, String> environment, ContextParameterLookup contextParameters, String contextName, String... envNames) {
        String contextValue = trimToNull(contextParameters.get(contextName));
        if (contextValue != null) {
            return contextValue;
        }
        for (String envName : envNames) {
            String envValue = trimToNull(environment.get(envName));
            if (envValue != null) {
                return envValue;
            }
        }
        return null;
    }

    private static String required(String value, String name) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new IllegalArgumentException(name + " is required");
        }
        return trimmed;
    }

    private static int parsePort(String value, int defaultValue) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(trimmed);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("SMTP port must be a number", ex);
        }
    }

    private static long parseLong(String value, long defaultValue, String label) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return defaultValue;
        }
        try {
            return Long.parseLong(trimmed);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(label + " must be a number of milliseconds", ex);
        }
    }

    private static boolean parseBoolean(String value, boolean defaultValue) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            return defaultValue;
        }
        return switch (trimmed.toLowerCase()) {
            case "true", "1", "yes", "y", "on" -> true;
            case "false", "0", "no", "n", "off" -> false;
            default -> throw new IllegalArgumentException("Boolean value must be true or false: " + trimmed);
        };
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    @FunctionalInterface
    interface ContextParameterLookup {
        String get(String name);
    }
}
