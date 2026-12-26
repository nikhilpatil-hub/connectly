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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@WebServlet(urlPatterns = {"/chat", "/chat/create"})
public class ChatServlet extends HttpServlet {
    private final MeetingDAO meetingDAO = new MeetingDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        HttpSession session = req.getSession(true);
        String defaultRoom = ConfigUtil.get("app.default_room", "lobby-chat");
        String selectedRoom = MeetingCodeUtil.normalize(req.getParameter("room"));
        if (!MeetingCodeUtil.isValid(selectedRoom)) {
            selectedRoom = defaultRoom;
        }

        Integer userId = (Integer) session.getAttribute("userId");
        try {
            meetingDAO.findOrCreate(selectedRoom, userId,
                    "lobby-chat".equals(selectedRoom) ? "General Team Lounge" : "Room " + selectedRoom);
            List<Meeting> rooms = meetingDAO.getAllChatRooms();
            Map<String, Integer> onlineCounts = new HashMap<>();
            Meeting currentRoom = null;
            for (Meeting m : rooms) {
                onlineCounts.put(m.getMeetingCode(), RoomRegistry.getActiveCount(m.getMeetingCode()));
                if (m.getMeetingCode().equalsIgnoreCase(selectedRoom)) {
                    currentRoom = m;
                }
            }
            if (currentRoom == null) {
                currentRoom = meetingDAO.findByCode(selectedRoom);
            }
            req.setAttribute("rooms", rooms);
            req.setAttribute("onlineCounts", onlineCounts);
            req.setAttribute("currentRoom", currentRoom);
            req.setAttribute("selectedRoomCode", selectedRoom);
        } catch (SQLException e) {
            e.printStackTrace();
            req.setAttribute("chatError", "Could not load chat rooms: " + e.getMessage());
            req.setAttribute("selectedRoomCode", selectedRoom);
        }

        String displayName = (String) session.getAttribute("userName");
        if (displayName == null || displayName.isBlank()) {
            displayName = (String) session.getAttribute("guestDisplayName");
        }
        req.setAttribute("chatDisplayName", displayName != null ? displayName : "Guest");
        req.getRequestDispatcher("/WEB-INF/views/chat.jsp").forward(req, resp);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if ("/chat/create".equals(req.getServletPath())) {
            String title = ValidationUtil.trim(req.getParameter("title"));
            String slug = MeetingCodeUtil.normalize(req.getParameter("roomCode"));
            if (!MeetingCodeUtil.isValid(slug)) {
                slug = MeetingCodeUtil.generate();
            }
            Integer userId = (Integer) req.getSession(true).getAttribute("userId");
            try {
                Meeting m = meetingDAO.findByCode(slug);
                if (m == null) {
                    m = new Meeting();
                    m.setMeetingCode(slug);
                    m.setTitle(title.isEmpty() ? "Channel " + slug : title);
                    m.setDescription("Team chat channel");
                    m.setHostUserId(userId);
                    m.setActive(true);
                    meetingDAO.create(m);
                }
                resp.sendRedirect(req.getContextPath() + "/chat?room=" + slug);
                return;
            } catch (SQLException e) {
                FlashUtil.setError(req, "Could not create channel: " + e.getMessage());
                resp.sendRedirect(req.getContextPath() + "/chat");
            }
        }
    }
}
