package com.connectly.filter;

import com.connectly.util.FlashUtil;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

@WebFilter(urlPatterns = {"/home", "/history", "/profile", "/meetings/*"})
public class AuthFilter implements Filter {
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;
        HttpSession session = req.getSession(false);

        if (session == null || session.getAttribute("userId") == null) {
            String target = req.getRequestURI();
            String query = req.getQueryString();
            if (query != null && !query.isBlank()) {
                target += "?" + query;
            }
            req.getSession(true).setAttribute("redirectAfterLogin", target);
            FlashUtil.setInfo(req, "Please sign in to continue.");
            resp.sendRedirect(req.getContextPath() + "/auth");
            return;
        }
        chain.doFilter(request, response);
    }
}
