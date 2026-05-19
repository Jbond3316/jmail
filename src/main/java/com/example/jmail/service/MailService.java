package com.example.jmail.service;

import com.example.jmail.config.MailConfig;
import com.example.jmail.model.MailRequest;
import jakarta.mail.Address;
import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Properties;

public final class MailService {
    private static final int MAX_RECIPIENTS = 100;
    private static final int MAX_SUBJECT_LENGTH = 255;
    private static final int MAX_BODY_LENGTH = 100_000;

    private final MailConfig config;
    private final Session session;
    private final MailTransport transport;

    public MailService(MailConfig config) {
        this(config, new SmtpMailTransport());
    }

    public MailService(MailConfig config, MailTransport transport) {
        this.config = config;
        this.session = createSession(config);
        this.transport = transport;
    }

    public String send(MailRequest request) throws MessagingException {
        MimeMessage message = createMessage(request);
        transport.send(message);
        return message.getMessageID();
    }

    MimeMessage createMessage(MailRequest request) throws MessagingException {
        validateRequest(request);

        MimeMessage message = new MimeMessage(session);
        try {
            message.setFrom(new InternetAddress(config.fromAddress(), config.fromName(), StandardCharsets.UTF_8.name()));
        } catch (UnsupportedEncodingException ex) {
            throw new MessagingException("Unable to encode sender display name", ex);
        }

        addRecipients(message, Message.RecipientType.TO, request.to());
        addRecipients(message, Message.RecipientType.CC, request.cc());
        addRecipients(message, Message.RecipientType.BCC, request.bcc());

        InternetAddress replyTo = parseSingleAddress(request.replyTo(), false);
        if (replyTo != null) {
            message.setReplyTo(new Address[]{replyTo});
        }

        message.setSubject(request.subject(), StandardCharsets.UTF_8.name());
        message.setText(request.body(), StandardCharsets.UTF_8.name());
        message.setHeader("X-Mailer", "jmail");
        message.saveChanges();
        return message;
    }

    private static Session createSession(MailConfig config) {
        Properties properties = new Properties();
        properties.put("mail.transport.protocol", "smtp");
        properties.put("mail.smtp.host", config.smtpHost());
        properties.put("mail.smtp.port", Integer.toString(config.smtpPort()));
        properties.put("mail.smtp.auth", Boolean.toString(config.smtpAuth()));
        properties.put("mail.smtp.starttls.enable", Boolean.toString(config.startTlsEnabled()));
        properties.put("mail.smtp.starttls.required", Boolean.toString(config.startTlsEnabled()));
        properties.put("mail.smtp.ssl.enable", Boolean.toString(config.sslEnabled()));
        properties.put("mail.smtp.connectiontimeout", Long.toString(config.connectionTimeout().toMillis()));
        properties.put("mail.smtp.timeout", Long.toString(config.readTimeout().toMillis()));
        properties.put("mail.smtp.writetimeout", Long.toString(config.writeTimeout().toMillis()));

        Authenticator authenticator = null;
        if (config.smtpAuth()) {
            authenticator = new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(config.smtpUsername(), config.smtpPassword());
                }
            };
        }

        return Session.getInstance(properties, authenticator);
    }

    private static void validateRequest(MailRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Mail request is required");
        }
        if (!request.hasRecipient()) {
            throw new IllegalArgumentException("At least one recipient is required");
        }
        if (containsHeaderBreak(request.subject())) {
            throw new IllegalArgumentException("Subject must not contain line breaks");
        }
        if (request.subject().isBlank()) {
            throw new IllegalArgumentException("Subject is required");
        }
        if (request.subject().length() > MAX_SUBJECT_LENGTH) {
            throw new IllegalArgumentException("Subject must be " + MAX_SUBJECT_LENGTH + " characters or fewer");
        }
        if (request.body().isBlank()) {
            throw new IllegalArgumentException("Message body is required");
        }
        if (request.body().length() > MAX_BODY_LENGTH) {
            throw new IllegalArgumentException("Message body must be " + MAX_BODY_LENGTH + " characters or fewer");
        }

        int recipientCount = request.to().size() + request.cc().size() + request.bcc().size();
        if (recipientCount > MAX_RECIPIENTS) {
            throw new IllegalArgumentException("Too many recipient fields");
        }
    }

    private static void addRecipients(MimeMessage message, Message.RecipientType recipientType, Collection<String> rawAddresses) throws MessagingException {
        List<InternetAddress> addresses = parseAddresses(rawAddresses);
        if (!addresses.isEmpty()) {
            message.addRecipients(recipientType, addresses.toArray(InternetAddress[]::new));
        }
    }

    private static List<InternetAddress> parseAddresses(Collection<String> rawAddresses) throws AddressException {
        return rawAddresses.stream()
                .flatMap(rawAddress -> List.of(parseAddressList(rawAddress)).stream())
                .peek(MailService::validateAddress)
                .toList();
    }

    private static InternetAddress[] parseAddressList(String rawAddress) {
        try {
            return InternetAddress.parse(requireNoHeaderBreaks(rawAddress, "Address"), true);
        } catch (AddressException ex) {
            throw new IllegalArgumentException("Invalid email address: " + rawAddress, ex);
        }
    }

    private static InternetAddress parseSingleAddress(String rawAddress, boolean required) {
        if (rawAddress == null || rawAddress.isBlank()) {
            if (required) {
                throw new IllegalArgumentException("Email address is required");
            }
            return null;
        }
        InternetAddress[] addresses = parseAddressList(rawAddress);
        if (addresses.length != 1) {
            throw new IllegalArgumentException("Expected exactly one email address");
        }
        validateAddress(addresses[0]);
        return addresses[0];
    }

    private static void validateAddress(InternetAddress address) {
        try {
            address.validate();
        } catch (AddressException ex) {
            throw new IllegalArgumentException("Invalid email address: " + address, ex);
        }
        requireNoHeaderBreaks(address.getAddress(), "Email address");
        requireNoHeaderBreaks(address.getPersonal(), "Email display name");
    }

    private static String requireNoHeaderBreaks(String value, String label) {
        if (containsHeaderBreak(value)) {
            throw new IllegalArgumentException(label + " must not contain line breaks");
        }
        return value;
    }

    private static boolean containsHeaderBreak(String value) {
        return value != null && (value.contains("\r") || value.contains("\n"));
    }
}
