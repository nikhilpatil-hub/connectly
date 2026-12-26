package com.connectly.util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Enterprise JDBC connection pool powered by HikariCP.
 * Supports environment-variable overrides (DB_DRIVER, DB_URL, DB_USERNAME, DB_PASSWORD),
 * automatic schema bootstrap, safe column migration, and graceful Tomcat shutdown.
 */
public final class DBConnection {
    private static volatile HikariDataSource dataSource;
    private static volatile boolean initialized = false;

    private DBConnection() {}

    private static synchronized HikariDataSource getDataSource() throws SQLException {
        if (dataSource != null && !dataSource.isClosed()) {
            return dataSource;
        }
        String driver = ConfigUtil.get("db.driver", "com.mysql.cj.jdbc.Driver");
        String url = ConfigUtil.get("db.url",
                "jdbc:mysql://localhost:3306/connectly?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8");
        String username = ConfigUtil.get("db.username", "root");
        String password = ConfigUtil.get("db.password", "");
        int maxPool = parseInt(ConfigUtil.get("db.pool.max_size", "12"), 12);
        int minIdle = parseInt(ConfigUtil.get("db.pool.min_idle", "2"), 2);
        long timeoutMs = parseLong(ConfigUtil.get("db.pool.connection_timeout_ms", "10000"), 10000L);

        HikariConfig config = new HikariConfig();
        config.setPoolName("ConnectlyHikariPool");
        config.setDriverClassName(driver);
        config.setJdbcUrl(url);
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(Math.max(1, maxPool));
        config.setMinimumIdle(Math.min(Math.max(0, minIdle), Math.max(1, maxPool)));
        config.setConnectionTimeout(timeoutMs);
        config.setIdleTimeout(300_000L);
        config.setMaxLifetime(1_800_000L);
        config.setAutoCommit(true);

        if (driver.toLowerCase().contains("mysql")) {
            config.addDataSourceProperty("cachePrepStmts", "true");
            config.addDataSourceProperty("prepStmtCacheSize", "250");
            config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        }

        try {
            dataSource = new HikariDataSource(config);
        } catch (RuntimeException e) {
            throw new SQLException("Failed to initialize HikariCP pool: " + e.getMessage(), e);
        }
        return dataSource;
    }

    public static Connection getConnection() throws SQLException {
        Connection conn = getDataSource().getConnection();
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

    /** Called by AppLifecycleListener on Tomcat undeploy/shutdown to release all pooled connections. */
    public static synchronized void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
        dataSource = null;
        initialized = false;
    }

    public static String getPoolStats() {
        if (dataSource == null || dataSource.isClosed()) {
            return "closed";
        }
        var mx = dataSource.getHikariPoolMXBean();
        if (mx == null) return "initializing";
        return String.format("active=%d, idle=%d, total=%d, awaiting=%d",
                mx.getActiveConnections(), mx.getIdleConnections(),
                mx.getTotalConnections(), mx.getThreadsAwaitingConnection());
    }

    public static boolean isH2() {
        String driver = ConfigUtil.get("db.driver", "");
        String url = ConfigUtil.get("db.url", "");
        return driver.toLowerCase().contains("h2") || url.toLowerCase().startsWith("jdbc:h2:");
    }

    private static void initializeSchemaIfNeeded(Connection conn) {
        String usersTable = "CREATE TABLE IF NOT EXISTS users ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, "
                + "name VARCHAR(100) NOT NULL, "
                + "username VARCHAR(60) NOT NULL UNIQUE, "
                + "email VARCHAR(150) NOT NULL UNIQUE, "
                + "password_hash VARCHAR(100) NOT NULL, "
                + "avatar_color VARCHAR(20) NOT NULL DEFAULT '#f97316', "
                + "bio VARCHAR(255) DEFAULT '', "
                + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)";

        String meetingsTable = "CREATE TABLE IF NOT EXISTS meetings ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, "
                + "meeting_code VARCHAR(40) NOT NULL UNIQUE, "
                + "title VARCHAR(150) NOT NULL DEFAULT 'Video Meeting', "
                + "description VARCHAR(500) DEFAULT '', "
                + "host_user_id INT NULL, "
                + "passcode VARCHAR(40) DEFAULT NULL, "
                + "is_locked TINYINT(1) NOT NULL DEFAULT 0, "
                + "waiting_room TINYINT(1) NOT NULL DEFAULT 0, "
                + "is_active TINYINT(1) NOT NULL DEFAULT 1, "
                + "scheduled_at TIMESTAMP NULL, "
                + "ended_at TIMESTAMP NULL, "
                + "created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP, "
                + "FOREIGN KEY (host_user_id) REFERENCES users(id) ON DELETE SET NULL)";

        String historyTable = "CREATE TABLE IF NOT EXISTS meeting_history ("
                + "id INT AUTO_INCREMENT PRIMARY KEY, "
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
                + "id INT AUTO_INCREMENT PRIMARY KEY, "
                + "meeting_code VARCHAR(40) NOT NULL, "
                + "sender_user_id INT NULL, "
                + "sender_name VARCHAR(100) NOT NULL, "
                + "recipient_name VARCHAR(100) NULL, "
                + "message_type VARCHAR(20) NOT NULL DEFAULT 'CHAT', "
                + "content TEXT NOT NULL, "
                + "attachment_name VARCHAR(255) NULL, "
                + "attachment_stored_name VARCHAR(255) NULL, "
                + "attachment_mime VARCHAR(120) NULL, "
                + "attachment_size BIGINT NULL, "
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

        // Safe additive column migrations for v1.0 databases upgraded to v1.1
        tryAddColumn(conn, "meetings", "waiting_room", "TINYINT(1) NOT NULL DEFAULT 0");
        tryAddColumn(conn, "messages", "attachment_name", "VARCHAR(255) NULL");
        tryAddColumn(conn, "messages", "attachment_stored_name", "VARCHAR(255) NULL");
        tryAddColumn(conn, "messages", "attachment_mime", "VARCHAR(120) NULL");
        tryAddColumn(conn, "messages", "attachment_size", "BIGINT NULL");

        // Seed demo users only if users table is empty
        try (Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
            if (rs.next() && rs.getInt(1) == 0) {
                String hash = PasswordUtil.hash("demo1234");
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO users (name, username, email, password_hash, avatar_color, bio) VALUES (?, ?, ?, ?, ?, ?)")) {
                    insertSeedUser(ps, "Demo Host", "demo", "demo@connectly.app", hash, "#f97316", "Senior Java Engineer & Host");
                    insertSeedUser(ps, "Rahul Sharma", "rahul", "rahul@connectly.app", hash, "#3b82f6", "Backend Engineer");
                    insertSeedUser(ps, "Priya Verma", "priya", "priya@connectly.app", hash, "#10b981", "Product Designer");
                }
                Integer demoId = findUserId(conn, "demo");
                Integer priyaId = findUserId(conn, "priya");
                if (demoId != null) {
                    insertSeedMeeting(conn, "lobby-chat", "General Team Lounge", "Open text & file chat room for everyone to collaborate anytime.", demoId, false, null);
                    insertSeedMeeting(conn, "welcome-room", "Welcome Demo Meeting", "Try camera, mic, screen share, whiteboard, and file sharing right here!", demoId, false, null);
                    insertSeedMeeting(conn, "team-standup", "Daily Engineering Standup", "Quick morning sync for Java backend, WebRTC & release updates.", demoId, false, new java.sql.Timestamp(System.currentTimeMillis() + 2L * 3600_000L));
                    insertSeedMeeting(conn, "project-demo", "Architecture Review Call", "Live demo of JDBC, HikariCP, Servlets, WebSockets & Whiteboard.", demoId, true, new java.sql.Timestamp(System.currentTimeMillis() + 24L * 3600_000L));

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
                        ps.setString(4, "Welcome to Connectly! Built with pure Jakarta EE 10 (Servlets 6.0, JSP 3.1, JDBC + HikariCP, WebSocket 2.1, WebRTC) on Apache Tomcat 10.1 — no Spring Boot!");
                        ps.executeUpdate();

                        if (priyaId != null) {
                            ps.setString(1, "welcome-room");
                            ps.setInt(2, priyaId);
                            ps.setString(3, "Priya Verma");
                            ps.setString(4, "Hey team! Audio, video, and live whiteboard look super crisp today.");
                            ps.executeUpdate();
                        }
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[DBConnection] Demo seed warning: " + e.getMessage());
        }
    }

    private static void tryAddColumn(Connection conn, String table, String column, String definition) {
        try (Statement st = conn.createStatement()) {
            st.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        } catch (SQLException ignored) {
            // Column already exists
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
                                          int hostId, boolean waitingRoom, java.sql.Timestamp scheduledAt) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO meetings (meeting_code, title, description, host_user_id, waiting_room, is_active, scheduled_at) VALUES (?, ?, ?, ?, ?, 1, ?)")) {
            ps.setString(1, code);
            ps.setString(2, title);
            ps.setString(3, desc);
            ps.setInt(4, hostId);
            ps.setInt(5, waitingRoom ? 1 : 0);
            if (scheduledAt != null) {
                ps.setTimestamp(6, scheduledAt);
            } else {
                ps.setNull(6, java.sql.Types.TIMESTAMP);
            }
            ps.executeUpdate();
        }
    }

    private static int parseInt(String val, int fallback) {
        try { return Integer.parseInt(val.trim()); } catch (Exception e) { return fallback; }
    }

    private static long parseLong(String val, long fallback) {
        try { return Long.parseLong(val.trim()); } catch (Exception e) { return fallback; }
    }
}
