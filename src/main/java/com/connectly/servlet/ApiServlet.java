package com.connectly.servlet;

import com.connectly.dao.MeetingDAO;
import com.connectly.dao.MessageDAO;
import com.connectly.model.ChatMessage;
import com.connectly.model.Meeting;
import com.connectly.util.DBConnection;
import com.connectly.util.MeetingCodeUtil;
import com.connectly.websocket.RoomRegistry;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

@WebServlet(urlPatterns = {"/api/room-info", "/api/room-messages", "/api/generate-code", "/api/health"})
public class ApiServlet extends HttpServlet {
    private static final Gson GSON = new Gson();
    private final MeetingDAO meetingDAO = new MeetingDAO();
    private final MessageDAO messageDAO = new MessageDAO();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setContentType("application/json; charset=UTF-8");
        String path = req.getServletPath();
        JsonObject out = new JsonObject();

        if ("/api/health".equals(path)) {
            boolean dbOk = false;
            String dbMsg = "ok";
            try (Connection c = DBConnection.getConnection()) {
                dbOk = c != null && c.isValid(2);
            } catch (SQLException e) {
                dbMsg = e.getMessage();
            }
            out.addProperty("status", dbOk ? "UP" : "DEGRADED");
            out.addProperty("service", "Connectly");
            out.addProperty("database", dbMsg);
            out.addProperty("pool", DBConnection.getPoolStats());
            if (!dbOk) resp.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            resp.getWriter().write(GSON.toJson(out));
            return;
        }

        if ("/api/generate-code".equals(path)) {
            out.addProperty("code", MeetingCodeUtil.generate());
            resp.getWriter().write(GSON.toJson(out));
            return;
        }

        String code = MeetingCodeUtil.normalize(req.getParameter("code"));
        if (!MeetingCodeUtil.isValid(code)) {
            resp.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.addProperty("error", "Invalid meeting code");
            resp.getWriter().write(GSON.toJson(out));
            return;
        }

        try {
            if ("/api/room-info".equals(path)) {
                Meeting m = meetingDAO.findByCode(code);
                out.addProperty("code", code);
                out.addProperty("exists", m != null);
                out.addProperty("title", m != null ? m.getTitle() : "Meeting " + code);
                out.addProperty("locked", m != null && m.isLocked());
                out.addProperty("waitingRoom", m != null && m.isWaitingRoom());
                out.addProperty("passcodeProtected", m != null && m.isPasscodeProtected());
                out.addProperty("activeParticipants", RoomRegistry.getActiveCount(code));
                out.addProperty("waitingParticipants", RoomRegistry.getPendingCount(code));
                resp.getWriter().write(GSON.toJson(out));
                return;
            }

            if ("/api/room-messages".equals(path)) {
                List<ChatMessage> list = messageDAO.getPublicTranscript(code);
                JsonArray arr = new JsonArray();
                for (ChatMessage cm : list) {
                    JsonObject j = new JsonObject();
                    j.addProperty("id", cm.getId());
                    j.addProperty("senderName", cm.getSenderName());
                    j.addProperty("messageType", cm.getMessageType());
                    j.addProperty("content", cm.getContent());
                    j.addProperty("time", cm.getFormattedTime());
                    if (cm.hasAttachment()) {
                        j.addProperty("attachmentName", cm.getAttachmentName());
                        j.addProperty("attachmentStoredName", cm.getAttachmentStoredName());
                        j.addProperty("attachmentSize", cm.getFormattedAttachmentSize());
                        j.addProperty("isImage", cm.isImageAttachment());
                    }
                    arr.add(j);
                }
                out.add("messages", arr);
                resp.getWriter().write(GSON.toJson(out));
            }
        } catch (SQLException e) {
            resp.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.addProperty("error", e.getMessage());
            resp.getWriter().write(GSON.toJson(out));
        }
    }
}
