package com.example.jmail.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProviderHintsTest {

    @Test
    void gmailIsRecognised() {
        ProviderHints.Hints h = ProviderHints.forEmail("alice@gmail.com");
        assertNotNull(h);
        assertEquals("smtp.gmail.com", h.smtpHost());
        assertEquals(587, h.smtpPort());
        assertTrue(h.smtpStartTls());
        assertEquals("imap.gmail.com", h.imapHost());
        assertEquals(993, h.imapPort());
        assertTrue(h.imapSsl());
    }

    @Test
    void unknownProviderReturnsNull() {
        assertNull(ProviderHints.forEmail("alice@example-corp-mail.local"));
    }

    @Test
    void caseInsensitive() {
        assertNotNull(ProviderHints.forEmail("Alice@Outlook.com"));
    }

    @Test
    void invalidInputReturnsNull() {
        assertNull(ProviderHints.forEmail(null));
        assertNull(ProviderHints.forEmail("no-at-sign"));
        assertNull(ProviderHints.forEmail("trailing@"));
    }
}
