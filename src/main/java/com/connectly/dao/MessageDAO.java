package com.connectly.dao;

import com.connectly.model.ChatMessage;
import com.connectly.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class MessageDAO {

    public ChatMessage save(ChatMessage msg) throws SQLException {
        String sql = "INSERT INTO messages (meeting_code, sender_user_id, sender_name, recipient_name, message_type, content, "
                + "attachment_name, attachment_stored_name, attachment_mime, attachment_size) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, msg.getMeetingCode().toLowerCase());
            if (msg.getSenderUserId() != null) {
                ps.setInt(2, msg.getSenderUserId());
            } else {
                ps.setNull(2, Types.INTEGER);
            }
            ps.setString(3, msg.getSenderName());
            if (msg.getRecipientName() != null && !msg.getRecipientName().isBlank()) {
                ps.setString(4, msg.getRecipientName().trim());
            } else {
                ps.setNull(4, Types.VARCHAR);
            }
            ps.setString(5, msg.getMessageType());
            ps.setString(6, msg.getContent());
            setNullableString(ps, 7, msg.getAttachmentName());
            setNullableString(ps, 8, msg.getAttachmentStoredName());
            setNullableString(ps, 9, msg.getAttachmentMime());
            if (msg.getAttachmentSize() != null) {
                ps.setLong(10, msg.getAttachmentSize());
            } else {
                ps.setNull(10, Types.BIGINT);
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    msg.setId(keys.getInt(1));
                }
            }
            return msg;
        }
    }

    public List<ChatMessage> getByRoom(String meetingCode, String viewerName, int limit) throws SQLException {
        String sql = "SELECT id, meeting_code, sender_user_id, sender_name, recipient_name, message_type, content, "
                + "attachment_name, attachment_stored_name, attachment_mime, attachment_size, created_at "
                + "FROM messages WHERE LOWER(meeting_code) = LOWER(?) "
                + "AND (recipient_name IS NULL OR recipient_name = '' OR LOWER(sender_name) = LOWER(?) OR LOWER(recipient_name) = LOWER(?)) "
                + "ORDER BY created_at ASC, id ASC LIMIT ?";
        List<ChatMessage> list = new ArrayList<>();
        String viewer = viewerName != null ? viewerName : "";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, meetingCode);
            ps.setString(2, viewer);
            ps.setString(3, viewer);
            ps.setInt(4, Math.max(1, Math.min(limit, 500)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public List<ChatMessage> getPublicTranscript(String meetingCode) throws SQLException {
        String sql = "SELECT id, meeting_code, sender_user_id, sender_name, recipient_name, message_type, content, "
                + "attachment_name, attachment_stored_name, attachment_mime, attachment_size, created_at "
                + "FROM messages WHERE LOWER(meeting_code) = LOWER(?) "
                + "AND (recipient_name IS NULL OR recipient_name = '') "
                + "ORDER BY created_at ASC, id ASC";
        List<ChatMessage> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, meetingCode);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
        }
        return list;
    }

    public ChatMessage findByStoredAttachment(String storedName) throws SQLException {
        String sql = "SELECT id, meeting_code, sender_user_id, sender_name, recipient_name, message_type, content, "
                + "attachment_name, attachment_stored_name, attachment_mime, attachment_size, created_at "
                + "FROM messages WHERE attachment_stored_name = ? LIMIT 1";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, storedName);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public int countByUser(int userId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM messages WHERE sender_user_id = ? AND message_type IN ('CHAT', 'FILE')";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    public int countByRoom(String meetingCode) throws SQLException {
        String sql = "SELECT COUNT(*) FROM messages WHERE LOWER(meeting_code) = LOWER(?) AND message_type IN ('CHAT', 'FILE')";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, meetingCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private void setNullableString(PreparedStatement ps, int idx, String val) throws SQLException {
        if (val != null && !val.isBlank()) {
            ps.setString(idx, val);
        } else {
            ps.setNull(idx, Types.VARCHAR);
        }
    }

    private ChatMessage mapRow(ResultSet rs) throws SQLException {
        ChatMessage m = new ChatMessage();
        m.setId(rs.getInt("id"));
        m.setMeetingCode(rs.getString("meeting_code"));
        int sid = rs.getInt("sender_user_id");
        m.setSenderUserId(rs.wasNull() ? null : sid);
        m.setSenderName(rs.getString("sender_name"));
        m.setRecipientName(rs.getString("recipient_name"));
        m.setMessageType(rs.getString("message_type"));
        m.setContent(rs.getString("content"));
        m.setAttachmentName(rs.getString("attachment_name"));
        m.setAttachmentStoredName(rs.getString("attachment_stored_name"));
        m.setAttachmentMime(rs.getString("attachment_mime"));
        long size = rs.getLong("attachment_size");
        m.setAttachmentSize(rs.wasNull() ? null : size);
        m.setCreatedAt(rs.getTimestamp("created_at"));
        return m;
    }
}
