package com.example.jmail.model;

import java.util.List;

/** Lightweight projection of a message returned in inbox listings. */
public record EmailSummary(
        long uid,
        int messageNumber,
        String subject,
        String fromAddress,
        String fromName,
        List<String> to,
        long sentAt,
        long receivedAt,
        boolean seen,
        boolean hasAttachments
) {}
