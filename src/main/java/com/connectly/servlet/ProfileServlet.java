package com.connectly.servlet;

import com.connectly.dao.MeetingDAO;
import com.connectly.dao.MessageDAO;
import com.connectly.dao.UserDAO;
import com.connectly.model.User;
import com.connectly.util.FlashUtil;
import com.connectly.util.PasswordUtil;
import com.connectly.util.ValidationUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;

@WebServlet(urlPatterns = {"/profile"})
public class ProfileServlet extends HttpServlet {
    private final UserDAO userDAO = new UserDAO();
    private final MeetingDAO meetingDAO = new MeetingDAO();
    private final MessageDAO messageDAO = new MessageDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Integer userId = (Integer) req.getSession(false).getAttribute("userId");
        try {
            User user = userDAO.findById(userId);
            req.setAttribute("profileUser", user);
            req.setAttribute("statHosted", meetingDAO.countHostedByUser(userId));
            req.setAttribute("statJoined", meetingDAO.countJoinedByUser(userId));
            req.setAttribute("statMessages", messageDAO.countByUser(userId));
        } catch (SQLException e) {
            e.printStackTrace();
            req.setAttribute("profileError", "Could not load profile: " + e.getMessage());
        }
        req.getRequestDispatcher("/WEB-INF/views/profile.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(false);
        Integer userId = (Integer) session.getAttribute("userId");
        String action = req.getParameter("action");

        try {
            if ("password".equals(action)) {
                String currentPwd = req.getParameter("currentPassword");
                String newPwd = req.getParameter("newPassword");
                String confirmPwd = req.getParameter("confirmPassword");

                User user = userDAO.findById(userId);
                if (user == null || !PasswordUtil.verify(currentPwd, user.getPasswordHash())) {
                    FlashUtil.setError(req, "Current password is incorrect.");
                } else if (newPwd == null || newPwd.length() < 6) {
                    FlashUtil.setError(req, "New password must be at least 6 characters.");
                } else if (!newPwd.equals(confirmPwd)) {
                    FlashUtil.setError(req, "New password and confirm password do not match.");
                } else {
                    userDAO.updatePassword(userId, PasswordUtil.hash(newPwd));
                    FlashUtil.setSuccess(req, "Password updated successfully.");
                }
                resp.sendRedirect(req.getContextPath() + "/profile");
                return;
            }

            // Update profile details
            String name = ValidationUtil.trim(req.getParameter("name"));
            String email = ValidationUtil.trim(req.getParameter("email")).toLowerCase();
            String avatarColor = ValidationUtil.trim(req.getParameter("avatarColor"));
            String bio = ValidationUtil.trim(req.getParameter("bio"));

            if (name.length() < 2) {
                FlashUtil.setError(req, "Name must be at least 2 characters.");
            } else if (!ValidationUtil.isValidEmail(email)) {
                FlashUtil.setError(req, "Please enter a valid email address.");
            } else if (userDAO.existsByEmail(email, userId)) {
                FlashUtil.setError(req, "That email is already used by another account.");
            } else {
                if (!avatarColor.matches("^#[0-9a-fA-F]{6}$")) {
                    avatarColor = ValidationUtil.pickAvatarColor(name);
                }
                if (bio.length() > 255) bio = bio.substring(0, 255);
                userDAO.updateProfile(userId, name, email, avatarColor, bio);
                User updated = userDAO.findById(userId);
                if (updated != null) {
                    AuthServlet.storeUserInSession(session, updated);
                }
                FlashUtil.setSuccess(req, "Profile updated!");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            FlashUtil.setError(req, "Database error: " + e.getMessage());
        }
        resp.sendRedirect(req.getContextPath() + "/profile");
    }
}
