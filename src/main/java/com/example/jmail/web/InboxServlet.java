package com.example.jmail.web;

import com.example.jmail.model.EmailSummary;
import com.example.jmail.model.MailAccount;
import com.example.jmail.service.MailService;

import jakarta.mail.MessagingException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@WebServlet("/api/inbox")
public class InboxServlet extends HttpServlet {

    private final MailService mail = new MailService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        MailAccount acct = Sessions.currentAccount(req);
        if (acct == null) {
            Json.writeError(resp, 401, "not authenticated");
            return;
        }
        String folder = req.getParameter("folder");
        int offset = parseInt(req.getParameter("offset"), 0);
        int limit = parseInt(req.getParameter("limit"), 25);
        boolean unread = "true".equalsIgnoreCase(req.getParameter("unread"));

        try {
            List<EmailSummary> messages = mail.listFolder(acct, folder, offset, limit, unread);
            Json.writeOk(resp, Map.of(
                    "folder", folder == null ? "INBOX" : folder,
                    "offset", offset,
                    "limit", limit,
                    "messages", messages));
        } catch (MessagingException e) {
            Json.writeError(resp, 502, MailService.describe(e));
        }
    }

    private static int parseInt(String s, int dflt) {
        if (s == null || s.isBlank()) return dflt;
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return dflt; }
    }
}
