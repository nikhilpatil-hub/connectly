package com.connectly.servlet;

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

@WebServlet(urlPatterns = {"/auth", "/login", "/register", "/logout"})
public class AuthServlet extends HttpServlet {
    private final UserDAO userDAO = new UserDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getServletPath();
        if ("/logout".equals(path)) {
            doLogout(req, resp);
            return;
        }
        HttpSession session = req.getSession(false);
        if (session != null && session.getAttribute("userId") != null) {
            resp.sendRedirect(req.getContextPath() + "/home");
            return;
        }
        String mode = "register".equals(req.getParameter("mode")) || "/register".equals(path) ? "register" : "login";
        req.setAttribute("authMode", mode);
        req.getRequestDispatcher("/WEB-INF/views/auth.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getServletPath();
        String action = req.getParameter("action");

        if ("/logout".equals(path) || "logout".equals(action)) {
            doLogout(req, resp);
            return;
        }
        if ("/register".equals(path) || "register".equals(action)) {
            handleRegister(req, resp);
            return;
        }
        handleLogin(req, resp);
    }

    private void handleLogin(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String identifier = ValidationUtil.trim(req.getParameter("username"));
        String password = req.getParameter("password");

        if (ValidationUtil.isBlank(identifier) || ValidationUtil.isBlank(password)) {
            req.setAttribute("authMode", "login");
            req.setAttribute("authError", "Please enter your username/email and password.");
            req.setAttribute("prevUsername", identifier);
            req.getRequestDispatcher("/WEB-INF/views/auth.jsp").forward(req, resp);
            return;
        }

        try {
            User user = userDAO.findByUsernameOrEmail(identifier);
            if (user == null || !PasswordUtil.verify(password, user.getPasswordHash())) {
                req.setAttribute("authMode", "login");
                req.setAttribute("authError", "Invalid username/email or password.");
                req.setAttribute("prevUsername", identifier);
                req.getRequestDispatcher("/WEB-INF/views/auth.jsp").forward(req, resp);
                return;
            }

            // Session fixation protection
            HttpSession oldSession = req.getSession(false);
            String redirectTarget = null;
            if (oldSession != null) {
                Object saved = oldSession.getAttribute("redirectAfterLogin");
                if (saved instanceof String) redirectTarget = (String) saved;
                oldSession.removeAttribute("redirectAfterLogin");
            }
            HttpSession session = req.getSession(true);
            try {
                req.changeSessionId();
            } catch (IllegalStateException ignored) {}

            storeUserInSession(session, user);
            FlashUtil.setSuccess(req, "Welcome back, " + user.getName() + "!");

            String fallback = req.getContextPath() + "/home";
            String safeDest = ValidationUtil.safeRedirectPath(redirectTarget, req.getContextPath(), fallback);
            resp.sendRedirect(safeDest);
        } catch (SQLException e) {
            e.printStackTrace();
            req.setAttribute("authMode", "login");
            req.setAttribute("authError", "Database error: " + e.getMessage());
            req.getRequestDispatcher("/WEB-INF/views/auth.jsp").forward(req, resp);
        }
    }

    private void handleRegister(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String name = ValidationUtil.trim(req.getParameter("name"));
        String username = ValidationUtil.trim(req.getParameter("username")).toLowerCase();
        String email = ValidationUtil.trim(req.getParameter("email")).toLowerCase();
        String password = req.getParameter("password");

        req.setAttribute("authMode", "register");
        req.setAttribute("prevName", name);
        req.setAttribute("prevUsername", username);
        req.setAttribute("prevEmail", email);

        if (ValidationUtil.isBlank(name) || name.length() < 2) {
            forwardError(req, resp, "Please enter your full name (at least 2 characters).");
            return;
        }
        if (!ValidationUtil.isValidUsername(username)) {
            forwardError(req, resp, "Username must be 3-40 characters (letters, numbers, _, ., -).");
            return;
        }
        if (!ValidationUtil.isValidEmail(email)) {
            forwardError(req, resp, "Please enter a valid email address.");
            return;
        }
        if (password == null || password.length() < 6) {
            forwardError(req, resp, "Password must be at least 6 characters long.");
            return;
        }

        try {
            if (userDAO.existsByUsername(username)) {
                forwardError(req, resp, "Username is already taken. Please choose another one.");
                return;
            }
            if (userDAO.existsByEmail(email, null)) {
                forwardError(req, resp, "An account with that email already exists.");
                return;
            }

            User user = new User();
            user.setName(name);
            user.setUsername(username);
            user.setEmail(email);
            user.setPasswordHash(PasswordUtil.hash(password));
            user.setAvatarColor(ValidationUtil.pickAvatarColor(name));
            user.setBio("");

            userDAO.create(user);

            HttpSession session = req.getSession(true);
            try {
                req.changeSessionId();
            } catch (IllegalStateException ignored) {}
            storeUserInSession(session, user);

            FlashUtil.setSuccess(req, "Account created! Welcome to Connectly, " + user.getName() + ".");
            resp.sendRedirect(req.getContextPath() + "/home");
        } catch (SQLException e) {
            e.printStackTrace();
            forwardError(req, resp, "Registration failed due to database error: " + e.getMessage());
        }
    }

    private void doLogout(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        FlashUtil.setInfo(req, "You have been signed out.");
        resp.sendRedirect(req.getContextPath() + "/");
    }

    private void forwardError(HttpServletRequest req, HttpServletResponse resp, String error)
            throws ServletException, IOException {
        req.setAttribute("authError", error);
        req.getRequestDispatcher("/WEB-INF/views/auth.jsp").forward(req, resp);
    }

    public static void storeUserInSession(HttpSession session, User user) {
        session.setAttribute("userId", user.getId());
        session.setAttribute("userName", user.getName());
        session.setAttribute("userUsername", user.getUsername());
        session.setAttribute("userEmail", user.getEmail());
        session.setAttribute("userAvatarColor", user.getAvatarColor());
        session.setAttribute("userInitials", user.getInitials());
        session.setMaxInactiveInterval(60 * 60 * 24); // 24 hours
    }
}
