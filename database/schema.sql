-- =============================================================================
-- Connectly — Complete MySQL 8.x Database Schema (v1.1)
-- Pure Classic Java (JDBC + HikariCP + Jakarta Servlet 6.0 + JSP + WebSocket 2.1)
-- NO Spring Boot
-- =============================================================================

CREATE DATABASE IF NOT EXISTS connectly
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE connectly;

-- 1. Users Table
CREATE TABLE IF NOT EXISTS users (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    username      VARCHAR(60)  NOT NULL UNIQUE,
    email         VARCHAR(150) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    avatar_color  VARCHAR(20)  NOT NULL DEFAULT '#f97316',
    bio           VARCHAR(255) DEFAULT '',
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

-- 2. Meetings Table (Instant, Scheduled, Passcode, Lock & Waiting Room)
CREATE TABLE IF NOT EXISTS meetings (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    meeting_code  VARCHAR(40)  NOT NULL UNIQUE,
    title         VARCHAR(150) NOT NULL DEFAULT 'Video Meeting',
    description   VARCHAR(500) DEFAULT '',
    host_user_id  INT          NULL,
    passcode      VARCHAR(40)  DEFAULT NULL,
    is_locked     TINYINT(1)   NOT NULL DEFAULT 0,
    waiting_room  TINYINT(1)   NOT NULL DEFAULT 0,
    is_active     TINYINT(1)   NOT NULL DEFAULT 1,
    scheduled_at  DATETIME     NULL,
    ended_at      DATETIME     NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_meetings_host
        FOREIGN KEY (host_user_id) REFERENCES users(id)
        ON DELETE SET NULL
) ENGINE=InnoDB;

-- 3. Meeting History / Attendance Log (Per-user join/leave with duration)
CREATE TABLE IF NOT EXISTS meeting_history (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    user_id          INT         NOT NULL,
    meeting_id       INT         NULL,
    meeting_code     VARCHAR(40) NOT NULL,
    meeting_title    VARCHAR(150) NOT NULL DEFAULT 'Video Meeting',
    role             VARCHAR(20) NOT NULL DEFAULT 'PARTICIPANT',
    joined_at        TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    left_at          DATETIME    NULL,
    duration_seconds INT         NOT NULL DEFAULT 0,
    CONSTRAINT fk_history_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_history_meeting
        FOREIGN KEY (meeting_id) REFERENCES meetings(id)
        ON DELETE SET NULL,
    INDEX idx_history_user (user_id, joined_at DESC),
    INDEX idx_history_code (meeting_code)
) ENGINE=InnoDB;

-- 4. Persistent Chat Messages Table (Group Chat, Private DMs & Secure Attachments)
CREATE TABLE IF NOT EXISTS messages (
    id                     INT AUTO_INCREMENT PRIMARY KEY,
    meeting_code           VARCHAR(40)  NOT NULL,
    sender_user_id         INT          NULL,
    sender_name            VARCHAR(100) NOT NULL,
    recipient_name         VARCHAR(100) NULL,
    message_type           VARCHAR(20)  NOT NULL DEFAULT 'CHAT',
    content                TEXT         NOT NULL,
    attachment_name        VARCHAR(255) NULL,
    attachment_stored_name VARCHAR(255) NULL,
    attachment_mime        VARCHAR(120) NULL,
    attachment_size        BIGINT       NULL,
    created_at             TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_messages_sender
        FOREIGN KEY (sender_user_id) REFERENCES users(id)
        ON DELETE SET NULL,
    INDEX idx_messages_room (meeting_code, created_at ASC)
) ENGINE=InnoDB;

-- =============================================================================
-- Seed Demo Data (Password for all demo users: demo1234)
-- Hash generated with BCrypt cost 10.
-- =============================================================================
INSERT IGNORE INTO users (name, username, email, password_hash, avatar_color, bio) VALUES
('Demo Host',    'demo',  'demo@connectly.app',  '$2a$10$4oFOLHubOLXZd4h1HaTV1ue/azjeqQQ6O0z3jkOHUwACiOehwYqMq', '#f97316', 'Senior Java Engineer & Meeting Host'),
('Rahul Sharma', 'rahul', 'rahul@connectly.app', '$2a$10$4oFOLHubOLXZd4h1HaTV1ue/azjeqQQ6O0z3jkOHUwACiOehwYqMq', '#3b82f6', 'Backend Engineer'),
('Priya Verma',  'priya', 'priya@connectly.app', '$2a$10$4oFOLHubOLXZd4h1HaTV1ue/azjeqQQ6O0z3jkOHUwACiOehwYqMq', '#10b981', 'Product Designer');

-- Default General Chat Room + Sample Meetings
INSERT IGNORE INTO meetings (meeting_code, title, description, host_user_id, is_active, waiting_room, scheduled_at) VALUES
('lobby-chat',   'General Team Lounge',       'Open text & file chat channel for everyone to collaborate anytime.', (SELECT id FROM users WHERE username='demo'), 1, 0, NULL),
('team-standup', 'Daily Engineering Standup', 'Quick morning sync for Java backend, WebRTC & release updates.',     (SELECT id FROM users WHERE username='demo'), 1, 0, DATE_ADD(NOW(), INTERVAL 2 HOUR)),
('project-demo', 'Architecture Review Call',  'Live demo of JDBC, HikariCP, Servlets, WebSockets & Whiteboard.',    (SELECT id FROM users WHERE username='demo'), 1, 1, DATE_ADD(NOW(), INTERVAL 1 DAY)),
('welcome-room', 'Welcome Demo Meeting',      'Try camera, mic, screen share, whiteboard, and file sharing here!',  (SELECT id FROM users WHERE username='demo'), 1, 0, NULL);

INSERT INTO meeting_history (user_id, meeting_id, meeting_code, meeting_title, role, duration_seconds)
SELECT u.id, m.id, m.meeting_code, m.title, 'HOST', 1420
FROM users u JOIN meetings m ON m.meeting_code = 'welcome-room'
WHERE u.username = 'demo'
AND NOT EXISTS (SELECT 1 FROM meeting_history WHERE user_id = u.id AND meeting_code = 'welcome-room');

INSERT INTO messages (meeting_code, sender_user_id, sender_name, message_type, content)
SELECT 'lobby-chat', u.id, 'Demo Host', 'CHAT', 'Welcome to Connectly! Pure Jakarta EE 10 (Servlets 6.0, JSP 3.1, JDBC + HikariCP, WebSocket 2.1, WebRTC) on Apache Tomcat 10.1 — zero Spring Boot.'
FROM users u WHERE u.username = 'demo'
AND NOT EXISTS (SELECT 1 FROM messages WHERE meeting_code = 'lobby-chat');

INSERT INTO messages (meeting_code, sender_user_id, sender_name, message_type, content)
SELECT 'welcome-room', u.id, 'Priya Verma', 'CHAT', 'Hey team! Audio, video, and live whiteboard look super crisp today.'
FROM users u WHERE u.username = 'priya'
AND NOT EXISTS (SELECT 1 FROM messages WHERE meeting_code = 'welcome-room');
