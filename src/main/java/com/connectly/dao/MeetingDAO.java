package com.connectly.dao;

import com.connectly.model.Meeting;
import com.connectly.model.MeetingHistory;
import com.connectly.util.DBConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

public class MeetingDAO {

    /** DTO returned for host attendance CSV export reports. */
    public static class AttendanceRecord {
        private final String userName;
        private final String username;
        private final String email;
        private final String role;
        private final Timestamp joinedAt;
        private final Timestamp leftAt;
        private final int durationSeconds;

        public AttendanceRecord(String userName, String username, String email, String role,
                                Timestamp joinedAt, Timestamp leftAt, int durationSeconds) {
            this.userName = userName;
            this.username = username;
            this.email = email;
            this.role = role;
            this.joinedAt = joinedAt;
            this.leftAt = leftAt;
            this.durationSeconds = durationSeconds;
        }

        public String getUserName() { return userName; }
        public String getUsername() { return username; }
        public String getEmail() { return email; }
        public String getRole() { return role; }
        public Timestamp getJoinedAt() { return joinedAt; }
        public Timestamp getLeftAt() { return leftAt; }
        public int getDurationSeconds() { return durationSeconds; }
    }

    public Meeting findByCode(String code) throws SQLException {
        String sql = "SELECT m.*, u.name AS host_name, "
                + "(SELECT COUNT(*) FROM messages msg WHERE msg.meeting_code = m.meeting_code) AS msg_count "
                + "FROM meetings m LEFT JOIN users u ON m.host_user_id = u.id "
                + "WHERE LOWER(m.meeting_code) = LOWER(?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapMeeting(rs) : null;
            }
        }
    }

    public Meeting create(Meeting meeting) throws SQLException {
        String sql = "INSERT INTO meetings (meeting_code, title, description, host_user_id, passcode, is_locked, waiting_room, is_active, scheduled_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, meeting.getMeetingCode());
            ps.setString(2, meeting.getTitle());
            ps.setString(3, meeting.getDescription());
            if (meeting.getHostUserId() != null) {
                ps.setInt(4, meeting.getHostUserId());
            } else {
                ps.setNull(4, Types.INTEGER);
            }
            if (meeting.getPasscode() != null && !meeting.getPasscode().isBlank()) {
                ps.setString(5, meeting.getPasscode().trim());
            } else {
                ps.setNull(5, Types.VARCHAR);
            }
            ps.setInt(6, meeting.isLocked() ? 1 : 0);
            ps.setInt(7, meeting.isWaitingRoom() ? 1 : 0);
            ps.setInt(8, meeting.isActive() ? 1 : 0);
            if (meeting.getScheduledAt() != null) {
                ps.setTimestamp(9, meeting.getScheduledAt());
            } else {
                ps.setNull(9, Types.TIMESTAMP);
            }
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    meeting.setId(keys.getInt(1));
                }
            }
            return meeting;
        }
    }

    public Meeting findOrCreate(String code, Integer hostUserId, String defaultTitle) throws SQLException {
        Meeting existing = findByCode(code);
        if (existing != null) {
            return existing;
        }
        Meeting m = new Meeting();
        m.setMeetingCode(code.toLowerCase());
        m.setTitle(defaultTitle != null && !defaultTitle.isBlank() ? defaultTitle : "Meeting " + code);
        m.setDescription("");
        m.setHostUserId(hostUserId);
        m.setActive(true);
        m.setLocked(false);
        m.setWaitingRoom(false);
        return create(m);
    }

    public boolean setLocked(String code, boolean locked) throws SQLException {
        String sql = "UPDATE meetings SET is_locked = ? WHERE LOWER(meeting_code) = LOWER(?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, locked ? 1 : 0);
            ps.setString(2, code);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean setWaitingRoom(String code, boolean enabled) throws SQLException {
        String sql = "UPDATE meetings SET waiting_room = ? WHERE LOWER(meeting_code) = LOWER(?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, enabled ? 1 : 0);
            ps.setString(2, code);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean endMeeting(String code) throws SQLException {
        String sql = "UPDATE meetings SET is_active = 0, ended_at = CURRENT_TIMESTAMP WHERE LOWER(meeting_code) = LOWER(?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean reactivateMeeting(String code) throws SQLException {
        String sql = "UPDATE meetings SET is_active = 1, ended_at = NULL WHERE LOWER(meeting_code) = LOWER(?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, code);
            return ps.executeUpdate() > 0;
        }
    }

    public boolean deleteMeetingByHost(int meetingId, int hostUserId) throws SQLException {
        String sql = "DELETE FROM meetings WHERE id = ? AND host_user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, meetingId);
            ps.setInt(2, hostUserId);
            return ps.executeUpdate() > 0;
        }
    }

    public List<Meeting> getUpcomingForUser(int userId) throws SQLException {
        String sql = "SELECT m.*, u.name AS host_name, "
                + "(SELECT COUNT(*) FROM messages msg WHERE msg.meeting_code = m.meeting_code) AS msg_count "
                + "FROM meetings m LEFT JOIN users u ON m.host_user_id = u.id "
                + "WHERE m.scheduled_at IS NOT NULL AND m.is_active = 1 AND m.host_user_id = ? "
                + "ORDER BY m.scheduled_at ASC LIMIT 20";
        List<Meeting> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapMeeting(rs));
                }
            }
        }
        return list;
    }

    public List<Meeting> getAllChatRooms() throws SQLException {
        String sql = "SELECT m.*, u.name AS host_name, "
                + "(SELECT COUNT(*) FROM messages msg WHERE msg.meeting_code = m.meeting_code) AS msg_count "
                + "FROM meetings m LEFT JOIN users u ON m.host_user_id = u.id "
                + "ORDER BY CASE WHEN m.meeting_code = 'lobby-chat' THEN 0 ELSE 1 END, m.created_at DESC LIMIT 30";
        List<Meeting> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(mapMeeting(rs));
            }
        }
        return list;
    }

    public int recordHistoryJoin(int userId, Meeting meeting, String role) throws SQLException {
        String sql = "INSERT INTO meeting_history (user_id, meeting_id, meeting_code, meeting_title, role) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, userId);
            if (meeting.getId() > 0) {
                ps.setInt(2, meeting.getId());
            } else {
                ps.setNull(2, Types.INTEGER);
            }
            ps.setString(3, meeting.getMeetingCode());
            ps.setString(4, meeting.getTitle());
            ps.setString(5, role);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        }
    }

    public void recordHistoryLeave(int historyId, int durationSeconds) {
        if (historyId <= 0) return;
        String sql = "UPDATE meeting_history SET left_at = CURRENT_TIMESTAMP, duration_seconds = ? WHERE id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, Math.max(durationSeconds, 0));
            ps.setInt(2, historyId);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[MeetingDAO] recordHistoryLeave failed: " + e.getMessage());
        }
    }

    public List<MeetingHistory> getHistoryForUser(int userId, String query) throws SQLException {
        boolean hasQuery = query != null && !query.isBlank();
        String sql = "SELECT h.*, "
                + "(SELECT COUNT(*) FROM messages msg WHERE msg.meeting_code = h.meeting_code) AS msg_count "
                + "FROM meeting_history h WHERE h.user_id = ? "
                + (hasQuery ? "AND (LOWER(h.meeting_code) LIKE LOWER(?) OR LOWER(h.meeting_title) LIKE LOWER(?)) " : "")
                + "ORDER BY h.joined_at DESC LIMIT 100";
        List<MeetingHistory> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            if (hasQuery) {
                String pattern = "%" + query.trim() + "%";
                ps.setString(2, pattern);
                ps.setString(3, pattern);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MeetingHistory h = new MeetingHistory();
                    h.setId(rs.getInt("id"));
                    h.setUserId(rs.getInt("user_id"));
                    int mid = rs.getInt("meeting_id");
                    h.setMeetingId(rs.wasNull() ? null : mid);
                    h.setMeetingCode(rs.getString("meeting_code"));
                    h.setMeetingTitle(rs.getString("meeting_title"));
                    h.setRole(rs.getString("role"));
                    h.setJoinedAt(rs.getTimestamp("joined_at"));
                    h.setLeftAt(rs.getTimestamp("left_at"));
                    h.setDurationSeconds(rs.getInt("duration_seconds"));
                    h.setMessageCount(rs.getInt("msg_count"));
                    list.add(h);
                }
            }
        }
        return list;
    }

    public List<AttendanceRecord> getAttendanceForMeeting(String meetingCode) throws SQLException {
        String sql = "SELECT u.name AS user_name, u.username, u.email, h.role, h.joined_at, h.left_at, h.duration_seconds "
                + "FROM meeting_history h JOIN users u ON h.user_id = u.id "
                + "WHERE LOWER(h.meeting_code) = LOWER(?) "
                + "ORDER BY h.joined_at ASC";
        List<AttendanceRecord> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, meetingCode);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new AttendanceRecord(
                            rs.getString("user_name"),
                            rs.getString("username"),
                            rs.getString("email"),
                            rs.getString("role"),
                            rs.getTimestamp("joined_at"),
                            rs.getTimestamp("left_at"),
                            rs.getInt("duration_seconds")
                    ));
                }
            }
        }
        return list;
    }

    public boolean deleteHistoryEntry(int historyId, int userId) throws SQLException {
        String sql = "DELETE FROM meeting_history WHERE id = ? AND user_id = ?";
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, historyId);
            ps.setInt(2, userId);
            return ps.executeUpdate() > 0;
        }
    }

    public int countHostedByUser(int userId) throws SQLException {
        return queryInt("SELECT COUNT(*) FROM meetings WHERE host_user_id = ?", userId);
    }

    public int countJoinedByUser(int userId) throws SQLException {
        return queryInt("SELECT COUNT(*) FROM meeting_history WHERE user_id = ?", userId);
    }

    public int countUpcomingByUser(int userId) throws SQLException {
        return queryInt("SELECT COUNT(*) FROM meetings WHERE host_user_id = ? AND scheduled_at IS NOT NULL AND is_active = 1", userId);
    }

    private int queryInt(String sql, int userId) throws SQLException {
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    private Meeting mapMeeting(ResultSet rs) throws SQLException {
        Meeting m = new Meeting();
        m.setId(rs.getInt("id"));
        m.setMeetingCode(rs.getString("meeting_code"));
        m.setTitle(rs.getString("title"));
        m.setDescription(rs.getString("description"));
        int hid = rs.getInt("host_user_id");
        m.setHostUserId(rs.wasNull() ? null : hid);
        m.setHostName(rs.getString("host_name"));
        m.setPasscode(rs.getString("passcode"));
        m.setLocked(rs.getInt("is_locked") == 1);
        m.setWaitingRoom(rs.getInt("waiting_room") == 1);
        m.setActive(rs.getInt("is_active") == 1);
        m.setScheduledAt(rs.getTimestamp("scheduled_at"));
        m.setEndedAt(rs.getTimestamp("ended_at"));
        m.setCreatedAt(rs.getTimestamp("created_at"));
        m.setMessageCount(rs.getInt("msg_count"));
        return m;
    }

    public Timestamp parseDateTimeLocal(String val) {
        if (val == null || val.isBlank()) return null;
        try {
            String normalized = val.trim().replace("T", " ");
            if (normalized.length() == 16) normalized += ":00";
            return Timestamp.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
