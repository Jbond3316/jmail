package com.example.jmail.web;

import com.example.jmail.model.MailAccount;
import com.example.jmail.service.MailService;

import jakarta.mail.MessagingException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;

@WebServlet("/api/folders")
public class FoldersServlet extends HttpServlet {

    private final MailService mail = new MailService();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        MailAccount acct = Sessions.currentAccount(req);
        if (acct == null) {
            Json.writeError(resp, 401, "not authenticated");
            return;
        }
        try {
            Json.writeOk(resp, Map.of("folders", mail.listFolders(acct)));
        } catch (MessagingException e) {
            Json.writeError(resp, 502, MailService.describe(e));
        }
    }
}
