package com.connectly.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Classic JDBC Connection helper.
 * Loads MySQL driver from config.properties and optionally initializes tables/demo users on first run.
 */
public final class DBConnection {
    private static final String DRIVER = ConfigUtil.get("db.driver", "com.mysql.cj.jdbc.Driver");
    private static final String URL = ConfigUtil.get("db.url",
            "jdbc:mysql://localhost:3306/connectly?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8");
    private static final String USERNAME = ConfigUtil.get("db.username", "root");
    private static final String PASSWORD = ConfigUtil.get("db.password", "");

    private static volatile boolean driverLoaded = false;
    private static volatile boolean initialized = false;

    private DBConnection() {}

    private static synchronized void ensureDriver() throws SQLException {
        if (driverLoaded) return;
        try {
            Class.forName(DRIVER);
            driverLoaded = true;
        } catch (ClassNotFoundException e) {
            throw new SQLException("JDBC Driver not found: " + DRIVER + ". Check pom.xml & classpath.", e);
        }
    }

    public static Connection getConnection() throws SQLException {
        ensureDriver();
        Connection conn = DriverManager.getConnection(URL, USERNAME, PASSWORD);
        if (!initialized && ConfigUtil.getBoolean("db.auto_init", true)) {
            synchronized (DBConnection.class) {
                if (!initialized) {
                    initializeSchemaIfNeeded(conn);
                    initialized = true;
                }
            }
        }
        return conn;
    }

    public static boolean isH2() {
        return DRIVER.toLowerCase().contains("h2") || URL.toLowerCase().startsWith("jdbc:h2:");
    }

    private static void initializeSchemaIfNeeded(Connection conn) {
        String idCol = isH2()
                ? "INT AUTO_INCREMENT PRIMARY KEY"
                : "INT AUTO_INCREMENT PRIMARY KEY";
        String textType = "TEXT";

        String usersTable = "CREATE TABLE IF NOT EXISTS users ("
                + "id " + idCol + ", "
                + "name VARCHAR(100) NOT NULL, "
                + "username VARCHAR(60) NOT NULL UNIQUE, "
                + "email VARCHAR(150) NOT NULL UNIQUE, "
                + "password_hash VARCHAR(100) NOT NULL, "
                + "avatar_color VARCHAR(20) NOT NULL DEFAULT '#f97316', "
                + "bio VARCHAR(255) DEFAULT '', "
                + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)";

        String meetingsTable = "CREATE TABLE IF NOT EXISTS meetings ("
                + "id " + idCol + ", "
                + "meeting_code VARCHAR(40) NOT NULL UNIQUE, "
                + "title VARCHAR(150) NOT NULL DEFAULT 'Video Meeting', "
                + "description VARCHAR(500) DEFAULT '', "
                + "host_user_id INT NULL, "
                + "passcode VARCHAR(40) DEFAULT NULL, "
                + "is_locked TINYINT(1) NOT NULL DEFAULT 0, "
                + "is_active TINYINT(1) NOT NULL DEFAULT 1, "
                + "scheduled_at TIMESTAMP NULL, "
                + "ended_at TIMESTAMP NULL, "
                + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                + "FOREIGN KEY (host_user_id) REFERENCES users(id) ON DELETE SET NULL)";

        String historyTable = "CREATE TABLE IF NOT EXISTS meeting_history ("
                + "id " + idCol + ", "
                + "user_id INT NOT NULL, "
                + "meeting_id INT NULL, "
                + "meeting_code VARCHAR(40) NOT NULL, "
                + "meeting_title VARCHAR(150) NOT NULL DEFAULT 'Video Meeting', "
                + "role VARCHAR(20) NOT NULL DEFAULT 'PARTICIPANT', "
                + "joined_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                + "left_at TIMESTAMP NULL, "
                + "duration_seconds INT NOT NULL DEFAULT 0, "
                + "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE, "
                + "FOREIGN KEY (meeting_id) REFERENCES meetings(id) ON DELETE SET NULL)";

        String messagesTable = "CREATE TABLE IF NOT EXISTS messages ("
                + "id " + idCol + ", "
                + "meeting_code VARCHAR(40) NOT NULL, "
                + "sender_user_id INT NULL, "
                + "sender_name VARCHAR(100) NOT NULL, "
                + "recipient_name VARCHAR(100) NULL, "
                + "message_type VARCHAR(20) NOT NULL DEFAULT 'CHAT', "
                + "content " + textType + " NOT NULL, "
                + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                + "FOREIGN KEY (sender_user_id) REFERENCES users(id) ON DELETE SET NULL)";

        try (Statement st = conn.createStatement()) {
            st.execute(usersTable);
            st.execute(meetingsTable);
            st.execute(historyTable);
            st.execute(messagesTable);
        } catch (SQLException e) {
            System.err.println("[DBConnection] Schema auto-init warning: " + e.getMessage());
            return;
        }

        // Seed demo users only if users table is empty
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
            if (rs.next() && rs.getInt(1) == 0) {
                String hash = PasswordUtil.hash("demo1234");
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO users (name, username, email, password_hash, avatar_color, bio) VALUES (?, ?, ?, ?, ?, ?)")) {
                    insertSeedUser(ps, "Demo Host", "demo", "demo@connectly.app", hash, "#f97316", "Full Stack Java Developer & Host");
                    insertSeedUser(ps, "Rahul Sharma", "rahul", "rahul@connectly.app", hash, "#3b82f6", "Backend Engineer");
                    insertSeedUser(ps, "Priya Verma", "priya", "priya@connectly.app", hash, "#10b981", "Product Designer");
                }
                Integer demoId = findUserId(conn, "demo");
                Integer priyaId = findUserId(conn, "priya");
                if (demoId != null) {
                    insertSeedMeeting(conn, "lobby-chat", "General Team Lounge", "Open text chat room for everyone to collaborate anytime.", demoId, null);
                    insertSeedMeeting(conn, "welcome-room", "Welcome Demo Meeting", "Try camera, mic, screen sharing, and real-time chat right here!", demoId, null);
                    insertSeedMeeting(conn, "team-standup", "Daily Engineering Standup", "Quick morning sync for Java backend & WebRTC updates.", demoId, new java.sql.Timestamp(System.currentTimeMillis() + 2L * 3600_000L));
                    insertSeedMeeting(conn, "project-demo", "Final Year Project Review", "Live demo of JDBC + Servlet + JSP video conferencing.", demoId, new java.sql.Timestamp(System.currentTimeMillis() + 24L * 3600_000L));

                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO meeting_history (user_id, meeting_code, meeting_title, role, duration_seconds) VALUES (?, ?, ?, ?, ?)")) {
                        ps.setInt(1, demoId);
                        ps.setString(2, "welcome-room");
                        ps.setString(3, "Welcome Demo Meeting");
                        ps.setString(4, "HOST");
                        ps.setInt(5, 1420);
                        ps.executeUpdate();
                    }

                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO messages (meeting_code, sender_user_id, sender_name, message_type, content) VALUES (?, ?, ?, 'CHAT', ?)")) {
                        ps.setString(1, "lobby-chat");
                        ps.setInt(2, demoId);
                        ps.setString(3, "Demo Host");
                        ps.setString(4, "Welcome to Connectly (Classic Java Edition)! Pure JDBC, Servlets, JSP, WebSocket & WebRTC — no Spring Boot!");
                        ps.executeUpdate();

                        if (priyaId != null) {
                            ps.setString(1, "welcome-room");
                            ps.setInt(2, priyaId);
                            ps.setString(3, "Priya Verma");
                            ps.setString(4, "Hey team! Audio and video quality looks super crisp today.");
                            ps.executeUpdate();
                        }
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[DBConnection] Demo seed warning: " + e.getMessage());
        }
    }

    private static void insertSeedUser(PreparedStatement ps, String name, String username, String email,
                                       String hash, String color, String bio) throws SQLException {
        ps.setString(1, name);
        ps.setString(2, username);
        ps.setString(3, email);
        ps.setString(4, hash);
        ps.setString(5, color);
        ps.setString(6, bio);
        ps.executeUpdate();
    }

    private static Integer findUserId(Connection conn, String username) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM users WHERE username = ?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : null;
            }
        }
    }

    private static void insertSeedMeeting(Connection conn, String code, String title, String desc,
                                          int hostId, java.sql.Timestamp scheduledAt) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO meetings (meeting_code, title, description, host_user_id, is_active, scheduled_at) VALUES (?, ?, ?, ?, 1, ?)")) {
            ps.setString(1, code);
            ps.setString(2, title);
            ps.setString(3, desc);
            ps.setInt(4, hostId);
            if (scheduledAt != null) {
                ps.setTimestamp(5, scheduledAt);
            } else {
                ps.setNull(5, java.sql.Types.TIMESTAMP);
            }
            ps.executeUpdate();
        }
    }
}
