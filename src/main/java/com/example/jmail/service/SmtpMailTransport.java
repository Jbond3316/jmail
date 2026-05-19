package com.example.jmail.service;

import jakarta.mail.MessagingException;
import jakarta.mail.Transport;
import jakarta.mail.internet.MimeMessage;

public final class SmtpMailTransport implements MailTransport {
    @Override
    public void send(MimeMessage message) throws MessagingException {
        Transport.send(message);
    }
}
