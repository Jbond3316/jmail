package com.example.jmail.web;

import com.example.jmail.model.MailAccount;
import com.example.jmail.service.MailService;
import com.example.jmail.service.ProviderHints;

import jakarta.mail.MessagingException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@WebServlet(urlPatterns = {"/api/login", "/api/whoami", "/api/logout", "/api/hints"})
public class LoginServlet extends HttpServlet {

    private final MailService mail = new MailService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getServletPath();
        if ("/api/whoami".equals(path)) {
            MailAccount acct = Sessions.currentAccount(req);
            if (acct == null) {
                Json.writeError(resp, 401, "not authenticated");
                return;
            }
            Map<String, Object> out = new HashMap<>();
            out.put("email", acct.getEmail());
            out.put("displayName", acct.getDisplayName());
            out.put("smtpHost", acct.getSmtpHost());
            out.put("imapHost", acct.getImapHost());
            Json.writeOk(resp, out);
            return;
        }
        if ("/api/hints".equals(path)) {
            String email = req.getParameter("email");
            ProviderHints.Hints h = ProviderHints.forEmail(email);
            if (h == null) {
                Json.writeOk(resp, Map.of("known", false));
                return;
            }
            Map<String, Object> out = new HashMap<>();
            out.put("known", true);
            out.put("smtpHost", h.smtpHost());
            out.put("smtpPort", h.smtpPort());
            out.put("smtpStartTls", h.smtpStartTls());
            out.put("imapHost", h.imapHost());
            out.put("imapPort", h.imapPort());
            out.put("imapSsl", h.imapSsl());
            Json.writeOk(resp, out);
            return;
        }
        Json.writeError(resp, 405, "method not allowed");
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String path = req.getServletPath();
        if ("/api/logout".equals(path)) {
            Sessions.clear(req);
            Json.writeOk(resp, Map.of("ok", true));
            return;
        }
        if (!"/api/login".equals(path)) {
            Json.writeError(resp, 404, "not found");
            return;
        }

        @SuppressWarnings("unchecked")
        Map<String, Object> body = Json.read(req.getInputStream(), Map.class);

        String email = str(body.get("email"));
        String password = str(body.get("password"));
        String username = str(body.get("username"));
        String displayName = str(body.get("displayName"));
        String smtpHost = str(body.get("smtpHost"));
        Integer smtpPort = intVal(body.get("smtpPort"));
        Boolean smtpTls = boolVal(body.get("smtpStartTls"));
        String imapHost = str(body.get("imapHost"));
        Integer imapPort = intVal(body.get("imapPort"));
        Boolean imapSsl = boolVal(body.get("imapSsl"));

        if (email == null || password == null) {
            Json.writeError(resp, 400, "email and password are required");
            return;
        }

        ProviderHints.Hints hints = ProviderHints.forEmail(email);
        if (smtpHost == null && hints != null) smtpHost = hints.smtpHost();
        if (smtpPort == null && hints != null) smtpPort = hints.smtpPort();
        if (smtpTls == null && hints != null) smtpTls = hints.smtpStartTls();
        if (imapHost == null && hints != null) imapHost = hints.imapHost();
        if (imapPort == null && hints != null) imapPort = hints.imapPort();
        if (imapSsl == null && hints != null) imapSsl = hints.imapSsl();

        if (smtpHost == null || imapHost == null || smtpPort == null || imapPort == null) {
            Json.writeError(resp, 400, "smtpHost, smtpPort, imapHost, imapPort are required for unknown providers");
            return;
        }
        if (smtpTls == null) smtpTls = true;
        if (imapSsl == null) imapSsl = true;

        MailAccount account = new MailAccount(
                email, username, password, displayName == null ? "" : displayName,
                smtpHost, smtpPort, smtpTls,
                imapHost, imapPort, imapSsl);

        try {
            mail.verifyLogin(account);
        } catch (MessagingException e) {
            Json.writeError(resp, 401, MailService.describe(e));
            return;
        }

        Sessions.setAccount(req, account);
        Json.writeOk(resp, Map.of(
                "email", account.getEmail(),
                "ok", true));
    }

    private static String str(Object o) {
        if (o == null) return null;
        String s = o.toString().trim();
        return s.isEmpty() ? null : s;
    }
    private static Integer intVal(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.intValue();
        try { return Integer.parseInt(o.toString().trim()); } catch (Exception e) { return null; }
    }
    private static Boolean boolVal(Object o) {
        if (o == null) return null;
        if (o instanceof Boolean b) return b;
        String s = o.toString().trim().toLowerCase();
        if (s.equals("true") || s.equals("1") || s.equals("yes")) return true;
        if (s.equals("false") || s.equals("0") || s.equals("no")) return false;
        return null;
    }
}
