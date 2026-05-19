package com.example.jmail.config;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MailConfigLoaderTest {
    @Test
    void loadsDefaultsFromEnvironment() {
        MailConfig config = MailConfigLoader.from(Map.of(
                "MAIL_SMTP_HOST", "smtp.example.com",
                "MAIL_SMTP_USERNAME", "mailer",
                "MAIL_SMTP_PASSWORD", "secret",
                "MAIL_FROM_ADDRESS", "noreply@example.com",
                "MAIL_ADMIN_TOKEN", "token"
        ));

        assertEquals("smtp.example.com", config.smtpHost());
        assertEquals(587, config.smtpPort());
        assertEquals("mailer", config.smtpUsername());
        assertEquals("noreply@example.com", config.fromAddress());
        assertEquals("JMail", config.fromName());
        assertTrue(config.smtpAuth());
        assertTrue(config.startTlsEnabled());
        assertFalse(config.sslEnabled());
        assertTrue(config.requireToken());
    }

    @Test
    void supportsUnauthenticatedLocalSmtpWhenExplicitlyConfigured() {
        MailConfig config = MailConfigLoader.from(Map.of(
                "MAIL_SMTP_HOST", "localhost",
                "MAIL_SMTP_AUTH", "false",
                "MAIL_REQUIRE_TOKEN", "false",
                "MAIL_FROM_ADDRESS", "dev@example.com"
        ));

        assertFalse(config.smtpAuth());
        assertFalse(config.requireToken());
        assertTrue(config.tokenMatches(null));
    }

    @Test
    void requiresTokenByDefault() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> MailConfigLoader.from(Map.of(
                "MAIL_SMTP_HOST", "smtp.example.com",
                "MAIL_SMTP_USERNAME", "mailer",
                "MAIL_SMTP_PASSWORD", "secret",
                "MAIL_FROM_ADDRESS", "noreply@example.com"
        )));

        assertEquals("MAIL_ADMIN_TOKEN is required unless MAIL_REQUIRE_TOKEN=false", error.getMessage());
    }

    @Test
    void rejectsInvalidBooleanValues() {
        assertThrows(IllegalArgumentException.class, () -> MailConfigLoader.from(Map.of(
                "MAIL_SMTP_HOST", "smtp.example.com",
                "MAIL_SMTP_AUTH", "maybe",
                "MAIL_FROM_ADDRESS", "noreply@example.com",
                "MAIL_ADMIN_TOKEN", "token"
        )));
    }
}
