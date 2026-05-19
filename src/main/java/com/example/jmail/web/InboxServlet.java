package com.example.jmail.web;

import com.example.jmail.config.MailSettings;
import com.example.jmail.config.MailSettingsLoader;
import com.example.jmail.model.InboundMail;
import com.example.jmail.service.MailService;
import jakarta.mail.MessagingException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

public class InboxServlet extends HttpServlet {
    private transient MailService mailService;
    private int defaultFetchLimit;

    @Override
    public void init() throws ServletException {
        try {
            MailSettings settings = MailSettingsLoader.load();
            this.mailService = new MailService(settings);
            this.defaultFetchLimit = settings.defaultFetchLimit();
        } catch (IllegalStateException ex) {
            throw new ServletException("Failed to initialize mail settings", ex);
        }
    }

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        int limit = parseLimit(req.getParameter("limit"));
        try {
            List<InboundMail> mails = mailService.fetchInbox(limit);
            String json = toJson(mails);
            writeJson(resp, HttpServletResponse.SC_OK, json);
        } catch (MessagingException ex) {
            String message = JsonUtil.escape(ex.getMessage());
            writeJson(resp, HttpServletResponse.SC_BAD_GATEWAY,
                    "{\"status\":\"error\",\"message\":\"" + message + "\"}");
        }
    }

    private int parseLimit(String value) {
        if (value == null || value.isBlank()) {
            return defaultFetchLimit;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return defaultFetchLimit;
        }
    }

    private String toJson(List<InboundMail> mails) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"status\":\"ok\",\"messages\":[");
        for (int i = 0; i < mails.size(); i++) {
            InboundMail mail = mails.get(i);
            if (i > 0) {
                sb.append(',');
            }
            sb.append("{\"from\":\"").append(JsonUtil.escape(mail.from()))
                    .append("\",\"subject\":\"").append(JsonUtil.escape(mail.subject()))
                    .append("\",\"sentAt\":\"").append(JsonUtil.escape(mail.sentAt().toString()))
                    .append("\",\"preview\":\"").append(JsonUtil.escape(mail.preview()))
                    .append("\"}");
        }
        sb.append("]}");
        return sb.toString();
    }

    private void writeJson(HttpServletResponse resp, int status, String json) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        resp.getWriter().write(json);
    }
}
