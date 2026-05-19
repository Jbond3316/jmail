package com.example.jmail.service;

import com.example.jmail.config.MailConfig;
import com.example.jmail.model.MailRequest;
import jakarta.mail.Message;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MailServiceTest {
    @Test
    void createsAndSendsMimeMessage() throws Exception {
        RecordingTransport transport = new RecordingTransport();
        MailService service = new MailService(config(), transport);

        String messageId = service.send(new MailRequest(
                List.of("Alice <alice@example.com>, bob@example.com"),
                List.of("carol@example.com"),
                List.of(),
                "support@example.com",
                "Hello",
                "Body"
        ));

        assertNotNull(messageId);
        assertNotNull(transport.message);
        assertEquals("Hello", transport.message.getSubject());
        assertEquals("JMail Tests <noreply@example.com>", transport.message.getFrom()[0].toString());
        assertEquals(2, transport.message.getRecipients(Message.RecipientType.TO).length);
        assertEquals(1, transport.message.getRecipients(Message.RecipientType.CC).length);
        assertEquals("support@example.com", transport.message.getReplyTo()[0].toString());
    }

    @Test
    void rejectsMissingRecipients() {
        MailService service = new MailService(config(), message -> {
        });

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> service.send(new MailRequest(
                List.of(),
                List.of(),
                List.of(),
                null,
                "Hello",
                "Body"
        )));

        assertEquals("At least one recipient is required", error.getMessage());
    }

    @Test
    void rejectsHeaderInjectionInSubject() {
        MailService service = new MailService(config(), message -> {
        });

        assertThrows(IllegalArgumentException.class, () -> service.send(new MailRequest(
                List.of("alice@example.com"),
                List.of(),
                List.of(),
                null,
                "Hello\r\nBcc: attacker@example.com",
                "Body"
        )));
    }

    @Test
    void rejectsInvalidAddress() {
        MailService service = new MailService(config(), message -> {
        });

        assertThrows(IllegalArgumentException.class, () -> service.send(new MailRequest(
                List.of("not an address"),
                List.of(),
                List.of(),
                null,
                "Hello",
                "Body"
        )));
    }

    private static MailConfig config() {
        return new MailConfig(
                "smtp.example.com",
                587,
                "mailer",
                "secret",
                "noreply@example.com",
                "JMail Tests",
                true,
                true,
                false,
                Duration.ofSeconds(10),
                Duration.ofSeconds(10),
                Duration.ofSeconds(10),
                true,
                "token"
        );
    }

    private static final class RecordingTransport implements MailTransport {
        private MimeMessage message;

        @Override
        public void send(MimeMessage message) {
            this.message = message;
        }
    }
}
