package com.example.jmail.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Connection details + credentials for a single mailbox. Stored on the HTTP
 * session after a successful {@code /api/login} so subsequent SMTP/IMAP
 * operations can re-authenticate against the upstream provider.
 *
 * <p>Note: this object intentionally lives only in server-side memory; it is
 * never serialized to the response body.
 */
public final class MailAccount implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String email;
    private final String username;
    private final String password;
    private final String displayName;

    private final String smtpHost;
    private final int smtpPort;
    private final boolean smtpStartTls;

    private final String imapHost;
    private final int imapPort;
    private final boolean imapSsl;

    public MailAccount(String email,
                       String username,
                       String password,
                       String displayName,
                       String smtpHost,
                       int smtpPort,
                       boolean smtpStartTls,
                       String imapHost,
                       int imapPort,
                       boolean imapSsl) {
        this.email = Objects.requireNonNull(email, "email");
        this.username = (username == null || username.isBlank()) ? email : username;
        this.password = Objects.requireNonNull(password, "password");
        this.displayName = displayName == null ? "" : displayName;
        this.smtpHost = Objects.requireNonNull(smtpHost, "smtpHost");
        this.smtpPort = smtpPort;
        this.smtpStartTls = smtpStartTls;
        this.imapHost = Objects.requireNonNull(imapHost, "imapHost");
        this.imapPort = imapPort;
        this.imapSsl = imapSsl;
    }

    public String getEmail() { return email; }
    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public String getDisplayName() { return displayName; }
    public String getSmtpHost() { return smtpHost; }
    public int getSmtpPort() { return smtpPort; }
    public boolean isSmtpStartTls() { return smtpStartTls; }
    public String getImapHost() { return imapHost; }
    public int getImapPort() { return imapPort; }
    public boolean isImapSsl() { return imapSsl; }
}
