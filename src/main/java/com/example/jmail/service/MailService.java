package com.example.jmail.service;

import com.example.jmail.model.EmailContent;
import com.example.jmail.model.EmailSummary;
import com.example.jmail.model.MailAccount;
import com.example.jmail.model.OutgoingMessage;

import jakarta.mail.Address;
import jakarta.mail.AuthenticationFailedException;
import jakarta.mail.BodyPart;
import jakarta.mail.Flags;
import jakarta.mail.Folder;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Store;
import jakarta.mail.Transport;
import jakarta.mail.UIDFolder;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.internet.MimeUtility;
import jakarta.mail.search.FlagTerm;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.Properties;

/**
 * Thin wrapper around Jakarta Mail that exposes the operations the webmail UI
 * needs: SMTP send, IMAP folder listing, IMAP fetch by UID, mark read, and
 * delete. Each call opens its own short-lived connection and closes it,
 * which keeps the threading model simple at the cost of a connect on each
 * request. (For higher throughput a session-bound IMAP connection pool would
 * be a reasonable next step.)
 */
public class MailService {

    /** Verifies credentials by opening (and closing) an IMAP connection. */
    public void verifyLogin(MailAccount account) throws MessagingException {
        Session session = imapSession(account);
        try (Store store = session.getStore(account.isImapSsl() ? "imaps" : "imap")) {
            store.connect(account.getImapHost(), account.getImapPort(),
                    account.getUsername(), account.getPassword());
        }
    }

    /** Sends a message via SMTP using the account's configured server. */
    public void send(MailAccount account, OutgoingMessage out) throws MessagingException {
        Objects.requireNonNull(out, "outgoing message");
        if (out.to() == null || out.to().isEmpty()) {
            throw new MessagingException("At least one recipient is required");
        }
        if (out.subject() == null) {
            throw new MessagingException("Subject is required (use empty string for no subject)");
        }

        Properties props = new Properties();
        props.put("mail.smtp.host", account.getSmtpHost());
        props.put("mail.smtp.port", String.valueOf(account.getSmtpPort()));
        props.put("mail.smtp.auth", "true");
        if (account.isSmtpStartTls()) {
            props.put("mail.smtp.starttls.enable", "true");
            props.put("mail.smtp.starttls.required", "true");
        }
        // Implicit TLS (e.g. port 465)
        if (account.getSmtpPort() == 465) {
            props.put("mail.smtp.ssl.enable", "true");
        }
        props.put("mail.smtp.connectiontimeout", "15000");
        props.put("mail.smtp.timeout", "30000");
        props.put("mail.smtp.writetimeout", "30000");

        Session session = Session.getInstance(props, new jakarta.mail.Authenticator() {
            @Override
            protected PasswordAuthentication getPasswordAuthentication() {
                return new PasswordAuthentication(account.getUsername(), account.getPassword());
            }
        });

        MimeMessage msg = new MimeMessage(session);
        try {
            String from = account.getEmail();
            if (account.getDisplayName() != null && !account.getDisplayName().isBlank()) {
                msg.setFrom(new InternetAddress(from, account.getDisplayName(), "UTF-8"));
            } else {
                msg.setFrom(new InternetAddress(from));
            }
            msg.setRecipients(Message.RecipientType.TO, parseAddresses(out.to()));
            if (out.cc() != null && !out.cc().isEmpty()) {
                msg.setRecipients(Message.RecipientType.CC, parseAddresses(out.cc()));
            }
            if (out.bcc() != null && !out.bcc().isEmpty()) {
                msg.setRecipients(Message.RecipientType.BCC, parseAddresses(out.bcc()));
            }
            msg.setSubject(out.subject(), "UTF-8");
            msg.setSentDate(new Date());
            String body = out.body() == null ? "" : out.body();
            if (out.html()) {
                msg.setContent(body, "text/html; charset=UTF-8");
            } else {
                msg.setText(body, "UTF-8");
            }
            msg.saveChanges();
        } catch (Exception e) {
            throw new MessagingException("Failed to build message: " + e.getMessage(), e);
        }

        Transport.send(msg);
    }

    /** Lists most-recent messages from the given folder (newest first). */
    public List<EmailSummary> listFolder(MailAccount account,
                                         String folderName,
                                         int offset,
                                         int limit,
                                         boolean unreadOnly) throws MessagingException {
        if (limit <= 0) limit = 25;
        if (limit > 200) limit = 200;
        if (offset < 0) offset = 0;

        Session session = imapSession(account);
        try (Store store = session.getStore(account.isImapSsl() ? "imaps" : "imap")) {
            store.connect(account.getImapHost(), account.getImapPort(),
                    account.getUsername(), account.getPassword());
            try (Folder folder = store.getFolder(folderName == null ? "INBOX" : folderName)) {
                folder.open(Folder.READ_ONLY);

                Message[] messages;
                if (unreadOnly) {
                    messages = folder.search(new FlagTerm(new Flags(Flags.Flag.SEEN), false));
                } else {
                    int total = folder.getMessageCount();
                    if (total == 0) return List.of();
                    int end = total - offset;
                    int start = Math.max(1, end - limit + 1);
                    if (end < 1) return List.of();
                    messages = folder.getMessages(start, end);
                }

                // Bulk-prefetch envelope + flags for performance.
                jakarta.mail.FetchProfile fp = new jakarta.mail.FetchProfile();
                fp.add(jakarta.mail.FetchProfile.Item.ENVELOPE);
                fp.add(jakarta.mail.FetchProfile.Item.FLAGS);
                fp.add(jakarta.mail.FetchProfile.Item.CONTENT_INFO);
                folder.fetch(messages, fp);

                UIDFolder uidFolder = (folder instanceof UIDFolder uf) ? uf : null;

                List<EmailSummary> out = new ArrayList<>(messages.length);
                // Walk newest -> oldest
                for (int i = messages.length - 1; i >= 0; i--) {
                    Message m = messages[i];
                    long uid = uidFolder != null ? uidFolder.getUID(m) : -1L;
                    Address[] froms = safeFrom(m);
                    String fromAddr = "";
                    String fromName = "";
                    if (froms != null && froms.length > 0 && froms[0] instanceof InternetAddress ia) {
                        fromAddr = ia.getAddress() == null ? "" : ia.getAddress();
                        fromName = ia.getPersonal() == null ? "" : ia.getPersonal();
                    } else if (froms != null && froms.length > 0) {
                        fromAddr = froms[0].toString();
                    }
                    Address[] tos = m.getRecipients(Message.RecipientType.TO);
                    boolean hasAttach = false;
                    try {
                        String ct = m.getContentType();
                        hasAttach = ct != null && ct.toLowerCase().startsWith("multipart/mixed");
                    } catch (MessagingException ignored) {}

                    long sent = m.getSentDate() != null ? m.getSentDate().getTime() : 0L;
                    long received = m.getReceivedDate() != null ? m.getReceivedDate().getTime() : 0L;

                    out.add(new EmailSummary(
                            uid,
                            m.getMessageNumber(),
                            safeSubject(m),
                            fromAddr,
                            fromName,
                            addressesToList(tos),
                            sent,
                            received,
                            m.isSet(Flags.Flag.SEEN),
                            hasAttach
                    ));
                }
                return out;
            }
        }
    }

    /** Fetches a message by UID (preferred) or by message number when uid <= 0. */
    public EmailContent fetchMessage(MailAccount account,
                                     String folderName,
                                     long uid,
                                     int messageNumber,
                                     boolean markRead) throws MessagingException, IOException {
        Session session = imapSession(account);
        try (Store store = session.getStore(account.isImapSsl() ? "imaps" : "imap")) {
            store.connect(account.getImapHost(), account.getImapPort(),
                    account.getUsername(), account.getPassword());
            try (Folder folder = store.getFolder(folderName == null ? "INBOX" : folderName)) {
                folder.open(markRead ? Folder.READ_WRITE : Folder.READ_ONLY);
                Message m;
                if (uid > 0 && folder instanceof UIDFolder uf) {
                    m = uf.getMessageByUID(uid);
                } else {
                    m = folder.getMessage(messageNumber);
                }
                if (m == null) {
                    throw new MessagingException("Message not found");
                }
                if (markRead) {
                    m.setFlag(Flags.Flag.SEEN, true);
                }
                return toContent(m, uid);
            }
        }
    }

    /** Deletes (flags + expunges) a message by UID. */
    public void delete(MailAccount account, String folderName, long uid) throws MessagingException {
        Session session = imapSession(account);
        try (Store store = session.getStore(account.isImapSsl() ? "imaps" : "imap")) {
            store.connect(account.getImapHost(), account.getImapPort(),
                    account.getUsername(), account.getPassword());
            try (Folder folder = store.getFolder(folderName == null ? "INBOX" : folderName)) {
                folder.open(Folder.READ_WRITE);
                if (!(folder instanceof UIDFolder uf)) {
                    throw new MessagingException("Folder does not support UIDs");
                }
                Message m = uf.getMessageByUID(uid);
                if (m == null) {
                    throw new MessagingException("Message not found");
                }
                m.setFlag(Flags.Flag.DELETED, true);
                folder.expunge();
            }
        }
    }

    /** Lists folder names available in the account. */
    public List<String> listFolders(MailAccount account) throws MessagingException {
        Session session = imapSession(account);
        try (Store store = session.getStore(account.isImapSsl() ? "imaps" : "imap")) {
            store.connect(account.getImapHost(), account.getImapPort(),
                    account.getUsername(), account.getPassword());
            Folder root = store.getDefaultFolder();
            List<String> out = new ArrayList<>();
            collectFolders(root, out);
            return out;
        }
    }

    // --- helpers ---------------------------------------------------------

    private static void collectFolders(Folder f, List<String> out) throws MessagingException {
        for (Folder child : f.list("*")) {
            if ((child.getType() & Folder.HOLDS_MESSAGES) != 0) {
                out.add(child.getFullName());
            }
        }
    }

    private static Session imapSession(MailAccount account) {
        Properties props = new Properties();
        String proto = account.isImapSsl() ? "imaps" : "imap";
        props.put("mail.store.protocol", proto);
        props.put("mail." + proto + ".host", account.getImapHost());
        props.put("mail." + proto + ".port", String.valueOf(account.getImapPort()));
        props.put("mail." + proto + ".connectiontimeout", "15000");
        props.put("mail." + proto + ".timeout", "30000");
        if (!account.isImapSsl()) {
            props.put("mail.imap.starttls.enable", "true");
        }
        return Session.getInstance(props);
    }

    private static InternetAddress[] parseAddresses(List<String> raw) throws AddressException {
        List<InternetAddress> all = new ArrayList<>();
        for (String s : raw) {
            if (s == null) continue;
            String t = s.trim();
            if (t.isEmpty()) continue;
            // Allow comma-separated entries inside a single string too.
            for (InternetAddress ia : InternetAddress.parse(t, true)) {
                all.add(ia);
            }
        }
        if (all.isEmpty()) {
            throw new AddressException("No valid recipients");
        }
        return all.toArray(new InternetAddress[0]);
    }

    private static List<String> addressesToList(Address[] addrs) {
        if (addrs == null) return List.of();
        List<String> out = new ArrayList<>(addrs.length);
        for (Address a : addrs) out.add(a.toString());
        return out;
    }

    private static Address[] safeFrom(Message m) {
        try {
            return m.getFrom();
        } catch (MessagingException e) {
            return new Address[0];
        }
    }

    private static String safeSubject(Message m) {
        try {
            String s = m.getSubject();
            return s == null ? "" : s;
        } catch (MessagingException e) {
            return "";
        }
    }

    /** Translate exceptions to a friendlier client-facing message. */
    public static String describe(MessagingException e) {
        if (e instanceof AuthenticationFailedException) {
            return "Authentication failed. Check username/password (if 2FA is on, use an app password).";
        }
        return e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
    }

    private EmailContent toContent(Message m, long uid) throws MessagingException, IOException {
        Address[] froms = safeFrom(m);
        String fromAddr = "";
        String fromName = "";
        if (froms != null && froms.length > 0 && froms[0] instanceof InternetAddress ia) {
            fromAddr = ia.getAddress() == null ? "" : ia.getAddress();
            fromName = ia.getPersonal() == null ? "" : ia.getPersonal();
        } else if (froms != null && froms.length > 0) {
            fromAddr = froms[0].toString();
        }

        BodyExtraction parts = new BodyExtraction();
        extractParts(m, parts);

        long sent = m.getSentDate() != null ? m.getSentDate().getTime() : 0L;
        long received = m.getReceivedDate() != null ? m.getReceivedDate().getTime() : 0L;

        return new EmailContent(
                uid,
                safeSubject(m),
                fromAddr,
                fromName,
                addressesToList(m.getRecipients(Message.RecipientType.TO)),
                addressesToList(m.getRecipients(Message.RecipientType.CC)),
                sent,
                received,
                m.isSet(Flags.Flag.SEEN),
                parts.text == null ? "" : parts.text,
                parts.html == null ? "" : parts.html,
                parts.attachments
        );
    }

    private static final class BodyExtraction {
        String text;
        String html;
        List<EmailContent.Attachment> attachments = new ArrayList<>();
    }

    private static void extractParts(Part part, BodyExtraction out) throws MessagingException, IOException {
        if (part == null) return;

        String disposition = part.getDisposition();
        boolean isAttachment = false;
        if (disposition != null) {
            if (disposition.equalsIgnoreCase(Part.ATTACHMENT)) {
                isAttachment = true;
            } else if (disposition.equalsIgnoreCase(Part.INLINE) && part.getFileName() != null) {
                isAttachment = true;
            }
        }

        if (isAttachment) {
            String name = part.getFileName();
            String decoded = name;
            try {
                if (name != null) decoded = MimeUtility.decodeText(name);
            } catch (Exception ignored) {}
            long size = -1;
            try { size = part.getSize(); } catch (Exception ignored) {}
            out.attachments.add(new EmailContent.Attachment(
                    decoded == null ? "attachment" : decoded,
                    safeContentType(part),
                    size));
            return;
        }

        if (part.isMimeType("text/plain") && out.text == null) {
            out.text = String.valueOf(part.getContent());
            return;
        }
        if (part.isMimeType("text/html") && out.html == null) {
            out.html = String.valueOf(part.getContent());
            return;
        }
        if (part.isMimeType("multipart/*")) {
            Object content = part.getContent();
            if (content instanceof Multipart mp) {
                for (int i = 0; i < mp.getCount(); i++) {
                    BodyPart child = mp.getBodyPart(i);
                    extractParts(child, out);
                }
            }
            return;
        }
        if (part.isMimeType("message/rfc822")) {
            Object content = part.getContent();
            if (content instanceof Part nested) {
                extractParts(nested, out);
            }
        }
    }

    private static String safeContentType(Part p) {
        try {
            String ct = p.getContentType();
            if (ct == null) return "application/octet-stream";
            int semi = ct.indexOf(';');
            return semi >= 0 ? ct.substring(0, semi).trim() : ct.trim();
        } catch (MessagingException e) {
            return "application/octet-stream";
        }
    }

    /** Helper that exists mostly for tests: read an InputStream into a byte array. */
    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) baos.write(buf, 0, n);
        return baos.toByteArray();
    }

    // Utility intentionally kept package-private; not part of the public API.
    @SuppressWarnings("unused")
    private static String join(List<String> parts) {
        return String.join(", ", parts);
    }

    @SuppressWarnings("unused")
    private static String fullDump(Address[] addrs) {
        return Arrays.toString(addrs);
    }
}
