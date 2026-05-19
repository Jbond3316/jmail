package com.example.jmail.model;

import java.util.List;

/** Payload accepted by {@code POST /api/send}. */
public record OutgoingMessage(
        List<String> to,
        List<String> cc,
        List<String> bcc,
        String subject,
        String body,
        boolean html
) {}
