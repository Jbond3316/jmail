package com.example.jmail.config;

public final class MailSettingsLoader {
    private MailSettingsLoader() {
    }

    public static MailSettings load() {
        String smtpHost = required("SMTP_HOST");
        int smtpPort = intValue("SMTP_PORT", 587);
        String smtpUsername = required("SMTP_USERNAME");
        String smtpPassword = required("SMTP_PASSWORD");
        boolean smtpStartTls = boolValue("SMTP_STARTTLS", true);
        boolean smtpSsl = boolValue("SMTP_SSL", false);

        String imapHost = required("IMAP_HOST");
        int imapPort = intValue("IMAP_PORT", 993);
        String imapUsername = required("IMAP_USERNAME");
        String imapPassword = required("IMAP_PASSWORD");
        boolean imapSsl = boolValue("IMAP_SSL", true);
        String imapFolder = value("IMAP_FOLDER", "INBOX");

        String fromAddress = value("MAIL_FROM", smtpUsername);
        int defaultFetchLimit = intValue("DEFAULT_FETCH_LIMIT", 20);

        return new MailSettings(
                smtpHost,
                smtpPort,
                smtpUsername,
                smtpPassword,
                smtpStartTls,
                smtpSsl,
                imapHost,
                imapPort,
                imapUsername,
                imapPassword,
                imapSsl,
                imapFolder,
                fromAddress,
                defaultFetchLimit
        );
    }

    private static String required(String key) {
        String val = System.getenv(key);
        if (val == null || val.isBlank()) {
            throw new IllegalStateException("Missing required environment variable: " + key);
        }
        return val;
    }

    private static String value(String key, String defaultValue) {
        String val = System.getenv(key);
        if (val == null || val.isBlank()) {
            return defaultValue;
        }
        return val;
    }

    private static int intValue(String key, int defaultValue) {
        String val = System.getenv(key);
        if (val == null || val.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(val);
        } catch (NumberFormatException ex) {
            throw new IllegalStateException("Invalid integer for environment variable " + key + ": " + val, ex);
        }
    }

    private static boolean boolValue(String key, boolean defaultValue) {
        String val = System.getenv(key);
        if (val == null || val.isBlank()) {
            return defaultValue;
        }
        return Boolean.parseBoolean(val);
    }
}
