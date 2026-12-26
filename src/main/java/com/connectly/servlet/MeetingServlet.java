package com.connectly.servlet;

import com.connectly.dao.MeetingDAO;
import com.connectly.model.Meeting;
import com.connectly.util.ConfigUtil;
import com.connectly.util.FlashUtil;
import com.connectly.util.MeetingCodeUtil;
import com.connectly.util.ValidationUtil;
import com.connectly.websocket.RoomRegistry;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.sql.SQLException;

@WebServlet(urlPatterns = {"/lobby/*", "/meet/*", "/join"})
public class MeetingServlet extends HttpServlet {
    private final MeetingDAO meetingDAO = new MeetingDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String servletPath = req.getServletPath();
        if ("/join".equals(servletPath)) {
            String rawCode = req.getParameter("code");
            String code = MeetingCodeUtil.normalize(rawCode);
            if (!MeetingCodeUtil.isValid(code)) {
                FlashUtil.setError(req, "Please enter a valid meeting code (3-40 letters/numbers).");
                resp.sendRedirect(req.getContextPath() + "/");
                return;
            }
            resp.sendRedirect(req.getContextPath() + "/lobby/" + code);
            return;
        }

        String pathInfo = req.getPathInfo();
        String code = MeetingCodeUtil.normalize(pathInfo != null ? pathInfo.replaceFirst("^/", "") : "");
        if (!MeetingCodeUtil.isValid(code)) {
            FlashUtil.setError(req, "Invalid meeting code.");
            resp.sendRedirect(req.getContextPath() + "/home");
            return;
        }

        HttpSession session = req.getSession(true); // Ensure HTTP session exists so WebSocket handshake can read user info
        Integer userId = (Integer) session.getAttribute("userId");

        Meeting meeting = null;
        try {
            meeting = meetingDAO.findOrCreate(code, userId, "Meeting " + code);
        } catch (SQLException e) {
            e.printStackTrace();
            meeting = new Meeting();
            meeting.setMeetingCode(code);
            meeting.setTitle("Meeting " + code);
            meeting.setActive(true);
        }

        boolean isHost = userId != null && meeting.getHostUserId() != null && meeting.getHostUserId().equals(userId);
        req.setAttribute("meeting", meeting);
        req.setAttribute("meetingCode", code);
        req.setAttribute("isHost", isHost);
        req.setAttribute("activeParticipants", RoomRegistry.getActiveCount(code));
        req.setAttribute("iceServersJson", ConfigUtil.getIceServersJson());

        String defaultName = (String) session.getAttribute("userName");
        String guestName = (String) session.getAttribute("guestDisplayName");
        req.setAttribute("prefillName", defaultName != null ? defaultName : (guestName != null ? guestName : ""));

        String view = "/meet".equals(servletPath) ? "/WEB-INF/views/meeting.jsp" : "/WEB-INF/views/lobby.jsp";
        req.getRequestDispatcher(view).forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        // From lobby form -> redirect straight to /meet/{code} with preferences stored in session
        String servletPath = req.getServletPath();
        if ("/join".equals(servletPath)) {
            String rawCode = req.getParameter("code");
            String code = MeetingCodeUtil.normalize(rawCode);
            if (!MeetingCodeUtil.isValid(code)) {
                FlashUtil.setError(req, "Please enter a valid meeting code or link.");
                HttpSession s = req.getSession(false);
                boolean loggedIn = s != null && s.getAttribute("userId") != null;
                resp.sendRedirect(req.getContextPath() + (loggedIn ? "/home" : "/"));
                return;
            }
            resp.sendRedirect(req.getContextPath() + "/lobby/" + code);
            return;
        }

        String pathInfo = req.getPathInfo();
        String code = MeetingCodeUtil.normalize(pathInfo != null ? pathInfo.replaceFirst("^/", "") : "");
        if (!MeetingCodeUtil.isValid(code)) {
            resp.sendRedirect(req.getContextPath() + "/home");
            return;
        }

        HttpSession session = req.getSession(true);
        String displayName = ValidationUtil.trim(req.getParameter("displayName"));
        if (!displayName.isEmpty()) {
            session.setAttribute("guestDisplayName", displayName);
        }
        String camOn = req.getParameter("camOn");
        String micOn = req.getParameter("micOn");
        String passcode = ValidationUtil.trim(req.getParameter("passcode"));
        String camDevice = ValidationUtil.trim(req.getParameter("camDevice"));
        String micDevice = ValidationUtil.trim(req.getParameter("micDevice"));

        session.setAttribute("meetPrefCam", !"false".equalsIgnoreCase(camOn));
        session.setAttribute("meetPrefMic", !"false".equalsIgnoreCase(micOn));
        session.setAttribute("meetPrefCamDevice", camDevice);
        session.setAttribute("meetPrefMicDevice", micDevice);
        session.setAttribute("meetPrefPasscode_" + code, passcode);

        resp.sendRedirect(req.getContextPath() + "/meet/" + code);
    }
}
