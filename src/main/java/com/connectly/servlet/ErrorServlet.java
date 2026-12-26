package com.connectly.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@WebServlet(urlPatterns = {"/error"})
public class ErrorServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Integer code = (Integer) req.getAttribute("jakarta.servlet.error.status_code");
        String msg = (String) req.getAttribute("jakarta.servlet.error.message");
        if (code == null) code = 404;
        if (msg == null || msg.isBlank()) {
            msg = (code == 404)
                    ? "The page or meeting room you are looking for does not exist."
                    : "Something went wrong on the server. Please try again.";
        }
        req.setAttribute("errorCode", code);
        req.setAttribute("errorMessage", msg);
        req.getRequestDispatcher("/WEB-INF/views/error.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        doGet(req, resp);
    }
}
