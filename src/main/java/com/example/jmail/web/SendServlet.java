package com.example.jmail.web;

import com.example.jmail.model.MailAccount;
import com.example.jmail.model.OutgoingMessage;
import com.example.jmail.service.MailService;

import jakarta.mail.MessagingException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

@WebServlet("/api/send")
public class SendServlet extends HttpServlet {

    private final MailService mail = new MailService();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        MailAccount acct = Sessions.currentAccount(req);
        if (acct == null) {
            Json.writeError(resp, 401, "not authenticated");
            return;
        }
        OutgoingMessage out;
        try {
            out = Json.read(req.getInputStream(), OutgoingMessage.class);
        } catch (IOException e) {
            Json.writeError(resp, 400, "invalid JSON: " + e.getMessage());
            return;
        }
        if (out == null) {
            Json.writeError(resp, 400, "request body required");
            return;
        }
        try {
            mail.send(acct, out);
            Json.writeOk(resp, Map.of("ok", true));
        } catch (MessagingException e) {
            Json.writeError(resp, 502, MailService.describe(e));
        }
    }
}
