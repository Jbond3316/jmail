package com.example.jmail.model;

import java.util.List;

/** Full message body returned by {@code GET /api/message}. */
public record EmailContent(
        long uid,
        String subject,
        String fromAddress,
        String fromName,
        List<String> to,
        List<String> cc,
        long sentAt,
        long receivedAt,
        boolean seen,
        String textBody,
        String htmlBody,
        List<Attachment> attachments
) {
    public record Attachment(String filename, String contentType, long size) {}
}
