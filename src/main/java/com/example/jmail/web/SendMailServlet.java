package com.example.jmail.web;

import com.example.jmail.config.MailSettings;
import com.example.jmail.config.MailSettingsLoader;
import com.example.jmail.service.MailService;
import jakarta.mail.MessagingException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

public class SendMailServlet extends HttpServlet {
    private transient MailService mailService;

    @Override
    public void init() throws ServletException {
        try {
            MailSettings settings = MailSettingsLoader.load();
            this.mailService = new MailService(settings);
        } catch (IllegalStateException ex) {
            throw new ServletException("Failed to initialize mail settings", ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        String to = trim(req.getParameter("to"));
        String subject = trim(req.getParameter("subject"));
        String body = trim(req.getParameter("body"));

        if (to.isBlank() || subject.isBlank() || body.isBlank()) {
            writeJson(resp, HttpServletResponse.SC_BAD_REQUEST,
                    "{\"status\":\"error\",\"message\":\"to, subject, and body are required\"}");
            return;
        }

        try {
            mailService.sendMessage(to, subject, body);
            writeJson(resp, HttpServletResponse.SC_OK, "{\"status\":\"ok\"}");
        } catch (MessagingException ex) {
            String message = JsonUtil.escape(ex.getMessage());
            writeJson(resp, HttpServletResponse.SC_BAD_GATEWAY,
                    "{\"status\":\"error\",\"message\":\"" + message + "\"}");
        }
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }

    private void writeJson(HttpServletResponse resp, int status, String json) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        resp.getWriter().write(json);
    }
}
