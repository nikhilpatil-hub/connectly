package com.connectly.servlet;

import com.connectly.dao.MeetingDAO;
import com.connectly.dao.MessageDAO;
import com.connectly.model.Meeting;
import com.connectly.model.MeetingHistory;
import com.connectly.util.FlashUtil;
import com.connectly.util.MeetingCodeUtil;
import com.connectly.util.ValidationUtil;
import com.connectly.websocket.RoomRegistry;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet(urlPatterns = {"/home", "/meetings/create", "/meetings/schedule", "/meetings/delete"})
public class HomeServlet extends HttpServlet {
    private final MeetingDAO meetingDAO = new MeetingDAO();
    private final MessageDAO messageDAO = new MessageDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        Integer userId = (Integer) req.getSession(false).getAttribute("userId");
        try {
            List<Meeting> upcoming = meetingDAO.getUpcomingForUser(userId);
            List<MeetingHistory> recentHistory = meetingDAO.getHistoryForUser(userId, null);
            if (recentHistory.size() > 6) {
                recentHistory = recentHistory.subList(0, 6);
            }
            Map<String, Integer> liveCounts = new HashMap<>();
            for (Meeting m : upcoming) {
                liveCounts.put(m.getMeetingCode(), RoomRegistry.getActiveCount(m.getMeetingCode()));
            }
            req.setAttribute("upcomingMeetings", upcoming);
            req.setAttribute("liveCounts", liveCounts);
            req.setAttribute("recentHistory", recentHistory);
            req.setAttribute("statHosted", meetingDAO.countHostedByUser(userId));
            req.setAttribute("statJoined", meetingDAO.countJoinedByUser(userId));
            req.setAttribute("statUpcoming", meetingDAO.countUpcomingByUser(userId));
            req.setAttribute("statMessages", messageDAO.countByUser(userId));
        } catch (SQLException e) {
            e.printStackTrace();
            req.setAttribute("dashboardError", "Could not load dashboard data: " + e.getMessage());
        }
        req.getRequestDispatcher("/WEB-INF/views/home.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getServletPath();
        Integer userId = (Integer) req.getSession(false).getAttribute("userId");

        try {
            if ("/meetings/create".equals(path)) {
                String title = ValidationUtil.trim(req.getParameter("title"));
                String passcode = ValidationUtil.trim(req.getParameter("passcode"));
                boolean waitingRoom = "on".equalsIgnoreCase(req.getParameter("waitingRoom"))
                        || "true".equalsIgnoreCase(req.getParameter("waitingRoom"));
                String code = MeetingCodeUtil.generate();

                Meeting m = new Meeting();
                m.setMeetingCode(code);
                m.setTitle(!title.isEmpty() ? title : "Instant Meeting");
                m.setDescription("Instant video conference room");
                m.setHostUserId(userId);
                m.setPasscode(passcode.isEmpty() ? null : passcode);
                m.setWaitingRoom(waitingRoom);
                m.setActive(true);
                m.setLocked(false);
                meetingDAO.create(m);

                resp.sendRedirect(req.getContextPath() + "/lobby/" + code);
                return;
            }

            if ("/meetings/schedule".equals(path)) {
                String title = ValidationUtil.trim(req.getParameter("title"));
                String description = ValidationUtil.trim(req.getParameter("description"));
                String scheduledAtRaw = ValidationUtil.trim(req.getParameter("scheduledAt"));
                String passcode = ValidationUtil.trim(req.getParameter("passcode"));
                boolean waitingRoom = "on".equalsIgnoreCase(req.getParameter("waitingRoom"))
                        || "true".equalsIgnoreCase(req.getParameter("waitingRoom"));

                if (title.isEmpty()) {
                    FlashUtil.setError(req, "Please enter a meeting title.");
                    resp.sendRedirect(req.getContextPath() + "/home");
                    return;
                }
                Timestamp scheduledAt = meetingDAO.parseDateTimeLocal(scheduledAtRaw);
                if (scheduledAt == null) {
                    scheduledAt = new Timestamp(System.currentTimeMillis() + 3600_000L);
                }

                Meeting m = new Meeting();
                m.setMeetingCode(MeetingCodeUtil.generate());
                m.setTitle(title);
                m.setDescription(description);
                m.setHostUserId(userId);
                m.setPasscode(passcode.isEmpty() ? null : passcode);
                m.setWaitingRoom(waitingRoom);
                m.setActive(true);
                m.setLocked(false);
                m.setScheduledAt(scheduledAt);
                meetingDAO.create(m);

                FlashUtil.setSuccess(req, "Meeting scheduled! Code: " + m.getMeetingCode());
                resp.sendRedirect(req.getContextPath() + "/home");
                return;
            }

            if ("/meetings/delete".equals(path)) {
                int meetingId = Integer.parseInt(req.getParameter("meetingId"));
                if (meetingDAO.deleteMeetingByHost(meetingId, userId)) {
                    FlashUtil.setSuccess(req, "Scheduled meeting deleted.");
                } else {
                    FlashUtil.setError(req, "Could not delete meeting.");
                }
                resp.sendRedirect(req.getContextPath() + "/home");
            }
        } catch (Exception e) {
            e.printStackTrace();
            FlashUtil.setError(req, "Action failed: " + e.getMessage());
            resp.sendRedirect(req.getContextPath() + "/home");
        }
    }
}
