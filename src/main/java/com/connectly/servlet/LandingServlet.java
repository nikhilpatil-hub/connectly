package com.connectly.servlet;

import com.connectly.util.MeetingCodeUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@WebServlet(urlPatterns = {"", "/"})
public class LandingServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setAttribute("guestMeetingCode", "welcome-room");
        req.setAttribute("randomCode", MeetingCodeUtil.generate());
        req.getRequestDispatcher("/WEB-INF/views/landing.jsp").forward(req, resp);
    }
}
