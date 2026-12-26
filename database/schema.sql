-- =============================================================================
-- Connectly — Complete MySQL 8.x Database Schema
-- Pure Classic Java (JDBC + Servlet + JSP + WebSocket) — NO Spring Boot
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

-- 2. Meetings Table (Instant & Scheduled Meetings)
CREATE TABLE IF NOT EXISTS meetings (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    meeting_code  VARCHAR(40)  NOT NULL UNIQUE,
    title         VARCHAR(150) NOT NULL DEFAULT 'Video Meeting',
    description   VARCHAR(500) DEFAULT '',
    host_user_id  INT          NULL,
    passcode      VARCHAR(40)  DEFAULT NULL,
    is_locked     TINYINT(1)   NOT NULL DEFAULT 0,
    is_active     TINYINT(1)   NOT NULL DEFAULT 1,
    scheduled_at  DATETIME     NULL,
    ended_at      DATETIME     NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_meetings_host
        FOREIGN KEY (host_user_id) REFERENCES users(id)
        ON DELETE SET NULL
) ENGINE=InnoDB;

-- 3. Meeting History Table (Per-user joined/hosted log with duration)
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

-- 4. Persistent Chat Messages Table (In-call Group Chat, DMs & Chat Hub)
CREATE TABLE IF NOT EXISTS messages (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    meeting_code    VARCHAR(40)  NOT NULL,
    sender_user_id  INT          NULL,
    sender_name     VARCHAR(100) NOT NULL,
    recipient_name  VARCHAR(100) NULL,
    message_type    VARCHAR(20)  NOT NULL DEFAULT 'CHAT',
    content         TEXT         NOT NULL,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_messages_sender
        FOREIGN KEY (sender_user_id) REFERENCES users(id)
        ON DELETE SET NULL,
    INDEX idx_messages_room (meeting_code, created_at ASC)
) ENGINE=InnoDB;

-- =============================================================================
-- Seed Demo Data (Demo Password is plain text below, BCrypt hashed in DB)
-- Demo Login 1: username=demo   | password=demo1234
-- Demo Login 2: username=rahul  | password=demo1234
-- Demo Login 3: username=priya  | password=demo1234
-- Note: hash below generated with BCrypt cost 10 for 'demo1234'
-- =============================================================================
-- The app also auto-seeds/repairs demo passwords on startup if DB is empty.
INSERT IGNORE INTO users (name, username, email, password_hash, avatar_color, bio) VALUES
('Demo Host',  'demo',  'demo@connectly.app',  '$2a$10$4oFOLHubOLXZd4h1HaTV1ue/azjeqQQ6O0z3jkOHUwACiOehwYqMq', '#f97316', 'Full Stack Java Developer & Meeting Host'),
('Rahul Sharma','rahul', 'rahul@connectly.app', '$2a$10$4oFOLHubOLXZd4h1HaTV1ue/azjeqQQ6O0z3jkOHUwACiOehwYqMq', '#3b82f6', 'Backend Engineer'),
('Priya Verma', 'priya', 'priya@connectly.app', '$2a$10$4oFOLHubOLXZd4h1HaTV1ue/azjeqQQ6O0z3jkOHUwACiOehwYqMq', '#10b981', 'Product Designer');

-- Default General Chat Room + Sample Meetings
INSERT IGNORE INTO meetings (meeting_code, title, description, host_user_id, is_active, scheduled_at) VALUES
('lobby-chat',    'General Team Lounge',       'Open text chat room for everyone to collaborate anytime.', (SELECT id FROM users WHERE username='demo'), 1, NULL),
('team-standup',  'Daily Engineering Standup', 'Quick morning sync for Java backend & WebRTC updates.',  (SELECT id FROM users WHERE username='demo'), 1, DATE_ADD(NOW(), INTERVAL 2 HOUR)),
('project-demo',  'Final Year Project Review', 'Live demo of JDBC + Servlet + JSP video conferencing.',  (SELECT id FROM users WHERE username='demo'), 1, DATE_ADD(NOW(), INTERVAL 1 DAY)),
('welcome-room',  'Welcome Demo Meeting',      'Try camera, mic, screen sharing, and chat right here!',  (SELECT id FROM users WHERE username='demo'), 1, NULL);

INSERT INTO meeting_history (user_id, meeting_id, meeting_code, meeting_title, role, duration_seconds)
SELECT u.id, m.id, m.meeting_code, m.title, 'HOST', 1420
FROM users u JOIN meetings m ON m.meeting_code = 'welcome-room'
WHERE u.username = 'demo'
AND NOT EXISTS (SELECT 1 FROM meeting_history WHERE user_id = u.id AND meeting_code = 'welcome-room');

INSERT INTO messages (meeting_code, sender_user_id, sender_name, message_type, content)
SELECT 'lobby-chat', u.id, 'Demo Host', 'CHAT', 'Welcome to Connectly (Classic Java Edition)! Built with pure JDBC, Servlets, JSP, WebSockets & WebRTC — zero Spring Boot!'
FROM users u WHERE u.username = 'demo'
AND NOT EXISTS (SELECT 1 FROM messages WHERE meeting_code = 'lobby-chat');

INSERT INTO messages (meeting_code, sender_user_id, sender_name, message_type, content)
SELECT 'welcome-room', u.id, 'Priya Verma', 'CHAT', 'Hey team! Audio and video quality looks super crisp today.'
FROM users u WHERE u.username = 'priya'
AND NOT EXISTS (SELECT 1 FROM messages WHERE meeting_code = 'welcome-room');
