package com.example.jmail.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

public interface MailTransport {
    void send(MimeMessage message) throws MessagingException;
}
