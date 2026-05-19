package com.example.jmail.web;

import com.example.jmail.model.EmailContent;
import com.example.jmail.model.MailAccount;
import com.example.jmail.service.MailService;

import jakarta.mail.MessagingException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

@WebServlet("/api/message")
public class MessageServlet extends HttpServlet {

    private final MailService mail = new MailService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        MailAccount acct = Sessions.currentAccount(req);
        if (acct == null) {
            Json.writeError(resp, 401, "not authenticated");
            return;
        }
        String folder = req.getParameter("folder");
        long uid = parseLong(req.getParameter("uid"), -1L);
        int num = parseInt(req.getParameter("num"), -1);
        boolean markRead = !"false".equalsIgnoreCase(req.getParameter("markRead"));
        if (uid <= 0 && num <= 0) {
            Json.writeError(resp, 400, "uid or num query parameter is required");
            return;
        }
        try {
            EmailContent content = mail.fetchMessage(acct, folder, uid, num, markRead);
            Json.writeOk(resp, content);
        } catch (MessagingException e) {
            Json.writeError(resp, 502, MailService.describe(e));
        }
    }

    @Override
    protected void doDelete(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        MailAccount acct = Sessions.currentAccount(req);
        if (acct == null) {
            Json.writeError(resp, 401, "not authenticated");
            return;
        }
        String folder = req.getParameter("folder");
        long uid = parseLong(req.getParameter("uid"), -1L);
        if (uid <= 0) {
            Json.writeError(resp, 400, "uid query parameter is required");
            return;
        }
        try {
            mail.delete(acct, folder, uid);
            Json.writeOk(resp, Map.of("ok", true, "uid", uid));
        } catch (MessagingException e) {
            Json.writeError(resp, 502, MailService.describe(e));
        }
    }

    private static int parseInt(String s, int d) {
        try { return s == null ? d : Integer.parseInt(s); } catch (Exception e) { return d; }
    }
    private static long parseLong(String s, long d) {
        try { return s == null ? d : Long.parseLong(s); } catch (Exception e) { return d; }
    }
}
