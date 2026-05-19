package com.example.jmail.model;

import java.time.ZonedDateTime;

public record InboundMail(
        String from,
        String subject,
        ZonedDateTime sentAt,
        String preview
) {
}
