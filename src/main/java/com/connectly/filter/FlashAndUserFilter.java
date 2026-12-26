package com.connectly.filter;

import com.connectly.util.ConfigUtil;
import com.connectly.util.FlashUtil;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

@WebFilter("/*")
public class FlashAndUserFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if (request instanceof HttpServletRequest) {
            HttpServletRequest req = (HttpServletRequest) request;
            String uri = req.getRequestURI();
            // Skip static assets
            if (!uri.contains("/css/") && !uri.contains("/js/") && !uri.contains("/images/")) {
                FlashUtil.moveFlashToRequest(req);
                req.setAttribute("appName", ConfigUtil.get("app.name", "Connectly"));
                HttpSession session = req.getSession(false);
                if (session != null && session.getAttribute("userId") != null) {
                    req.setAttribute("isLoggedIn", true);
                    req.setAttribute("currentUserId", session.getAttribute("userId"));
                    req.setAttribute("currentUserName", session.getAttribute("userName"));
                    req.setAttribute("currentUsername", session.getAttribute("userUsername"));
                    req.setAttribute("currentUserEmail", session.getAttribute("userEmail"));
                    req.setAttribute("currentUserColor", session.getAttribute("userAvatarColor"));
                    req.setAttribute("currentUserInitials", session.getAttribute("userInitials"));
                } else {
                    req.setAttribute("isLoggedIn", false);
                }
            }
        }
        chain.doFilter(request, response);
    }
}
