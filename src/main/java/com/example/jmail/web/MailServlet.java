package com.example.jmail.web;

import com.example.jmail.config.MailConfig;
import com.example.jmail.config.MailConfigLoader;
import com.example.jmail.model.MailRequest;
import com.example.jmail.service.MailService;
import jakarta.mail.MessagingException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@WebServlet(name = "MailServlet", urlPatterns = "/send")
public final class MailServlet extends HttpServlet {
    private transient MailService mailService;
    private transient MailConfig mailConfig;
    private transient RuntimeException startupFailure;

    @Override
    public void init() throws ServletException {
        try {
            mailConfig = MailConfigLoader.fromServletContext(getServletContext());
            mailService = new MailService(mailConfig);
        } catch (RuntimeException ex) {
            startupFailure = ex;
            getServletContext().log("Mail system configuration failed", ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");

        if (startupFailure != null) {
            writeHtml(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Mail system is not configured: " + startupFailure.getMessage());
            return;
        }
        if (!mailConfig.tokenMatches(firstTokenValue(request))) {
            writeHtml(response, HttpServletResponse.SC_UNAUTHORIZED, "Invalid or missing mail token.");
            return;
        }

        MailRequest mailRequest = MailRequest.fromForm(
                request.getParameter("to"),
                request.getParameter("cc"),
                request.getParameter("bcc"),
                request.getParameter("replyTo"),
                request.getParameter("subject"),
                request.getParameter("body")
        );

        try {
            String messageId = mailService.send(mailRequest);
            writeHtml(response, HttpServletResponse.SC_ACCEPTED, "Mail accepted for delivery. Message ID: " + nullSafe(messageId));
        } catch (IllegalArgumentException ex) {
            writeHtml(response, HttpServletResponse.SC_BAD_REQUEST, ex.getMessage());
        } catch (MessagingException ex) {
            getServletContext().log("Mail delivery failed", ex);
            writeHtml(response, HttpServletResponse.SC_BAD_GATEWAY, "SMTP delivery failed. Check server logs for details.");
        }
    }

    private static String firstTokenValue(HttpServletRequest request) {
        String header = request.getHeader("X-Mail-Token");
        if (header != null && !header.isBlank()) {
            return header;
        }
        return request.getParameter("token");
    }

    private static void writeHtml(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/html; charset=UTF-8");
        response.getWriter().write("""
                <!doctype html>
                <html lang="en">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width, initial-scale=1">
                  <title>JMail result</title>
                  <style>body{font-family:system-ui,sans-serif;max-width:720px;margin:3rem auto;padding:0 1rem;line-height:1.5}</style>
                </head>
                <body>
                  <h1>JMail</h1>
                  <p>%s</p>
                  <p><a href="./">Send another message</a></p>
                </body>
                </html>
                """.formatted(escapeHtml(message)));
    }

    private static String escapeHtml(String value) {
        return nullSafe(value)
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
