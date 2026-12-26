package com.connectly.servlet;

import com.connectly.dao.MeetingDAO;
import com.connectly.dao.MessageDAO;
import com.connectly.model.ChatMessage;
import com.connectly.model.Meeting;
import com.connectly.model.MeetingHistory;
import com.connectly.util.FlashUtil;
import com.connectly.util.MeetingCodeUtil;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.List;

@WebServlet(urlPatterns = {"/history", "/history/delete", "/transcript/*"})
public class HistoryServlet extends HttpServlet {
    private final MeetingDAO meetingDAO = new MeetingDAO();
    private final MessageDAO messageDAO = new MessageDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String path = req.getServletPath();
        if ("/transcript".equals(path)) {
            handleTranscript(req, resp);
            return;
        }

        Integer userId = (Integer) req.getSession(false).getAttribute("userId");
        String query = req.getParameter("q");
        try {
            List<MeetingHistory> history = meetingDAO.getHistoryForUser(userId, query);
            req.setAttribute("historyList", history);
            req.setAttribute("searchQuery", query != null ? query : "");
        } catch (SQLException e) {
            e.printStackTrace();
            req.setAttribute("historyError", "Failed to load history: " + e.getMessage());
        }
        req.getRequestDispatcher("/WEB-INF/views/history.jsp").forward(req, resp);
    }

    private void handleTranscript(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String pathInfo = req.getPathInfo();
        String code = MeetingCodeUtil.normalize(pathInfo != null ? pathInfo.replaceFirst("^/", "") : "");
        if (!MeetingCodeUtil.isValid(code)) {
            FlashUtil.setError(req, "Invalid meeting code.");
            resp.sendRedirect(req.getContextPath() + "/history");
            return;
        }

        try {
            Meeting meeting = meetingDAO.findByCode(code);
            List<ChatMessage> messages = messageDAO.getPublicTranscript(code);

            if ("1".equals(req.getParameter("download"))) {
                resp.setContentType("text/plain; charset=UTF-8");
                resp.setHeader("Content-Disposition", "attachment; filename=\"chat-" + code + ".txt\"");
                try (PrintWriter out = resp.getWriter()) {
                    out.println("Connectly — Chat Transcript");
                    out.println("Meeting: " + (meeting != null ? meeting.getTitle() : code));
                    out.println("Room Code: " + code);
                    out.println("================================================");
                    for (ChatMessage cm : messages) {
                        out.printf("[%s] %s: %s%n", cm.getFormattedDateTime(), cm.getSenderName(), cm.getContent());
                    }
                    if (messages.isEmpty()) {
                        out.println("(No public chat messages recorded for this meeting.)");
                    }
                }
                return;
            }

            req.setAttribute("meeting", meeting);
            req.setAttribute("meetingCode", code);
            req.setAttribute("messages", messages);
            req.getRequestDispatcher("/WEB-INF/views/transcript.jsp").forward(req, resp);
        } catch (SQLException e) {
            e.printStackTrace();
            FlashUtil.setError(req, "Could not load chat transcript: " + e.getMessage());
            resp.sendRedirect(req.getContextPath() + "/history");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        if ("/history/delete".equals(req.getServletPath())) {
            Integer userId = (Integer) req.getSession(false).getAttribute("userId");
            try {
                int historyId = Integer.parseInt(req.getParameter("historyId"));
                if (meetingDAO.deleteHistoryEntry(historyId, userId)) {
                    FlashUtil.setSuccess(req, "History entry removed.");
                } else {
                    FlashUtil.setError(req, "Entry not found or not permitted.");
                }
            } catch (Exception e) {
                FlashUtil.setError(req, "Failed to delete history entry.");
            }
            resp.sendRedirect(req.getContextPath() + "/history");
        }
    }
}
