package com.example.jmail.service;

import com.example.jmail.config.MailSettings;
import com.example.jmail.model.InboundMail;
import jakarta.mail.BodyPart;
import jakarta.mail.Folder;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.Store;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import java.io.IOException;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Properties;
import java.util.regex.Pattern;

public class MailService {
    private static final Pattern HTML_TAGS = Pattern.compile("<[^>]+>");

    private final MailSettings settings;

    public MailService(MailSettings settings) {
        this.settings = settings;
    }

    public void sendMessage(String to, String subject, String body) throws MessagingException {
        Session smtpSession = Session.getInstance(buildSmtpProperties());

        MimeMessage message = new MimeMessage(smtpSession);
        message.setFrom(new InternetAddress(settings.fromAddress()));
        message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to, false));
        message.setSubject(subject);
        message.setText(body);
        message.setSentDate(new Date());

        try (Transport transport = smtpSession.getTransport("smtp")) {
            transport.connect(
                    settings.smtpHost(),
                    settings.smtpPort(),
                    settings.smtpUsername(),
                    settings.smtpPassword()
            );
            transport.sendMessage(message, message.getAllRecipients());
        }
    }

    public List<InboundMail> fetchInbox(int requestedLimit) throws MessagingException {
        int limit = Math.max(1, Math.min(requestedLimit, 100));
        Session imapSession = Session.getInstance(buildImapProperties());
        List<InboundMail> inbound = new ArrayList<>();
        Store store = null;
        Folder inboxFolder = null;

        try {
            store = imapSession.getStore(settings.imapSsl() ? "imaps" : "imap");
            store.connect(
                    settings.imapHost(),
                    settings.imapPort(),
                    settings.imapUsername(),
                    settings.imapPassword()
            );

            inboxFolder = store.getFolder(settings.imapFolder());
            inboxFolder.open(Folder.READ_ONLY);

            int total = inboxFolder.getMessageCount();
            if (total == 0) {
                return inbound;
            }

            int start = Math.max(1, total - limit + 1);
            Message[] messages = inboxFolder.getMessages(start, total);
            for (int i = messages.length - 1; i >= 0; i--) {
                Message message = messages[i];
                Date sent = message.getSentDate();
                ZonedDateTime sentAt = sent == null
                        ? ZonedDateTime.now(ZoneOffset.UTC)
                        : sent.toInstant().atZone(ZoneOffset.UTC);
                inbound.add(new InboundMail(
                        formatFrom(message),
                        safe(message.getSubject()),
                        sentAt,
                        extractPreview(message)
                ));
            }
            return inbound;
        } finally {
            if (inboxFolder != null && inboxFolder.isOpen()) {
                inboxFolder.close(false);
            }
            if (store != null && store.isConnected()) {
                store.close();
            }
        }
    }

    private Properties buildSmtpProperties() {
        Properties props = new Properties();
        props.put("mail.smtp.host", settings.smtpHost());
        props.put("mail.smtp.port", Integer.toString(settings.smtpPort()));
        props.put("mail.smtp.auth", "true");
        props.put("mail.smtp.starttls.enable", Boolean.toString(settings.smtpStartTls()));
        props.put("mail.smtp.ssl.enable", Boolean.toString(settings.smtpSsl()));
        props.put("mail.transport.protocol", "smtp");
        return props;
    }

    private Properties buildImapProperties() {
        Properties props = new Properties();
        String prefix = settings.imapSsl() ? "mail.imaps" : "mail.imap";
        props.put(prefix + ".host", settings.imapHost());
        props.put(prefix + ".port", Integer.toString(settings.imapPort()));
        props.put("mail.store.protocol", settings.imapSsl() ? "imaps" : "imap");
        return props;
    }

    private String formatFrom(Message message) throws MessagingException {
        if (message.getFrom() == null || message.getFrom().length == 0) {
            return "";
        }
        return message.getFrom()[0].toString();
    }

    private String extractPreview(Message message) {
        try {
            String content = extractText(message.getContent());
            content = content.replaceAll("\\s+", " ").trim();
            if (content.length() <= 200) {
                return content;
            }
            return content.substring(0, 200) + "...";
        } catch (MessagingException | IOException ex) {
            return "";
        }
    }

    private String extractText(Object content) throws MessagingException, IOException {
        if (content == null) {
            return "";
        }
        if (content instanceof String text) {
            return text;
        }
        if (content instanceof Multipart multipart) {
            String fallback = "";
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart part = multipart.getBodyPart(i);
                if (part.isMimeType("text/plain")) {
                    return extractText(part.getContent());
                }
                if (part.isMimeType("text/html")) {
                    fallback = stripHtml(extractText(part.getContent()));
                } else if (part.getContent() instanceof Multipart nested) {
                    String nestedText = extractText(nested);
                    if (!nestedText.isBlank()) {
                        return nestedText;
                    }
                }
            }
            return fallback;
        }
        return "";
    }

    private String stripHtml(String html) {
        return HTML_TAGS.matcher(html).replaceAll(" ");
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }
}
