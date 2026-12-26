package com.connectly.util;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

public final class FlashUtil {
    private static final String SUCCESS_KEY = "flashSuccess";
    private static final String ERROR_KEY = "flashError";
    private static final String INFO_KEY = "flashInfo";

    private FlashUtil() {}

    public static void setSuccess(HttpServletRequest req, String msg) {
        req.getSession(true).setAttribute(SUCCESS_KEY, msg);
    }

    public static void setError(HttpServletRequest req, String msg) {
        req.getSession(true).setAttribute(ERROR_KEY, msg);
    }

    public static void setInfo(HttpServletRequest req, String msg) {
        req.getSession(true).setAttribute(INFO_KEY, msg);
    }

    public static void moveFlashToRequest(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        if (session == null) return;
        move(session, req, SUCCESS_KEY);
        move(session, req, ERROR_KEY);
        move(session, req, INFO_KEY);
    }

    private static void move(HttpSession session, HttpServletRequest req, String key) {
        Object val = session.getAttribute(key);
        if (val != null) {
            req.setAttribute(key, val);
            session.removeAttribute(key);
        }
    }
}
