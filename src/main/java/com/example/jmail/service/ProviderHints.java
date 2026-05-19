package com.example.jmail.service;

import java.util.Locale;
import java.util.Map;

/**
 * Looks up sensible SMTP/IMAP defaults for well-known providers based on the
 * email's domain. Used by the login form to pre-fill server fields.
 */
public final class ProviderHints {

    public record Hints(String smtpHost, int smtpPort, boolean smtpStartTls,
                        String imapHost, int imapPort, boolean imapSsl) {}

    private static final Map<String, Hints> KNOWN = Map.ofEntries(
            Map.entry("gmail.com",      new Hints("smtp.gmail.com",      587, true,  "imap.gmail.com",        993, true)),
            Map.entry("googlemail.com", new Hints("smtp.gmail.com",      587, true,  "imap.gmail.com",        993, true)),
            Map.entry("outlook.com",    new Hints("smtp-mail.outlook.com", 587, true, "outlook.office365.com", 993, true)),
            Map.entry("hotmail.com",    new Hints("smtp-mail.outlook.com", 587, true, "outlook.office365.com", 993, true)),
            Map.entry("live.com",       new Hints("smtp-mail.outlook.com", 587, true, "outlook.office365.com", 993, true)),
            Map.entry("office365.com",  new Hints("smtp.office365.com",  587, true,  "outlook.office365.com", 993, true)),
            Map.entry("yahoo.com",      new Hints("smtp.mail.yahoo.com", 587, true,  "imap.mail.yahoo.com",   993, true)),
            Map.entry("icloud.com",     new Hints("smtp.mail.me.com",    587, true,  "imap.mail.me.com",      993, true)),
            Map.entry("me.com",         new Hints("smtp.mail.me.com",    587, true,  "imap.mail.me.com",      993, true)),
            Map.entry("aol.com",        new Hints("smtp.aol.com",        587, true,  "imap.aol.com",          993, true)),
            Map.entry("zoho.com",       new Hints("smtp.zoho.com",       587, true,  "imap.zoho.com",         993, true)),
            Map.entry("fastmail.com",   new Hints("smtp.fastmail.com",   587, true,  "imap.fastmail.com",     993, true)),
            Map.entry("protonmail.com", new Hints("127.0.0.1",          1025, false, "127.0.0.1",            1143, false)) // proton requires bridge
    );

    private ProviderHints() {}

    public static Hints forEmail(String email) {
        if (email == null) return null;
        int at = email.indexOf('@');
        if (at < 0 || at == email.length() - 1) return null;
        String domain = email.substring(at + 1).toLowerCase(Locale.ROOT).trim();
        return KNOWN.get(domain);
    }
}
