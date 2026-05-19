package com.example.jmail.web;

import com.example.jmail.model.MailAccount;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/** Helpers for stashing the {@link MailAccount} on the HTTP session. */
public final class Sessions {

    public static final String ACCOUNT_ATTR = "mail.account";

    private Sessions() {}

    public static MailAccount currentAccount(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) return null;
        Object o = session.getAttribute(ACCOUNT_ATTR);
        return o instanceof MailAccount ma ? ma : null;
    }

    public static void setAccount(HttpServletRequest req, MailAccount account) {
        HttpSession session = req.getSession(true);
        session.setAttribute(ACCOUNT_ATTR, account);
    }

    public static void clear(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.invalidate();
        }
    }
}
