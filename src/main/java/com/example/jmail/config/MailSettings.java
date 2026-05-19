package com.example.jmail.config;

public record MailSettings(
        String smtpHost,
        int smtpPort,
        String smtpUsername,
        String smtpPassword,
        boolean smtpStartTls,
        boolean smtpSsl,
        String imapHost,
        int imapPort,
        String imapUsername,
        String imapPassword,
        boolean imapSsl,
        String imapFolder,
        String fromAddress,
        int defaultFetchLimit
) {
}
