package com.example.jmail.model;

import java.util.List;

public record MailRequest(
        List<String> to,
        List<String> cc,
        List<String> bcc,
        String replyTo,
        String subject,
        String body
) {
    public MailRequest {
        to = List.copyOf(to == null ? List.of() : to);
        cc = List.copyOf(cc == null ? List.of() : cc);
        bcc = List.copyOf(bcc == null ? List.of() : bcc);
        subject = trimToEmpty(subject);
        body = trimToEmpty(body);
        replyTo = trimToNull(replyTo);
    }

    public static MailRequest fromForm(String to, String cc, String bcc, String replyTo, String subject, String body) {
        return new MailRequest(
                listOf(to),
                listOf(cc),
                listOf(bcc),
                replyTo,
                subject,
                body
        );
    }

    public boolean hasRecipient() {
        return !to.isEmpty() || !cc.isEmpty() || !bcc.isEmpty();
    }

    private static List<String> listOf(String value) {
        String trimmed = trimToNull(value);
        return trimmed == null ? List.of() : List.of(trimmed);
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
