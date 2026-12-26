# Connectly — Real-Time Video Conferencing & Collaboration Platform

![Java](https://img.shields.io/badge/Java-17-orange?logo=openjdk)
![Jakarta EE](https://img.shields.io/badge/Jakarta%20EE-10-blue)
![Apache Tomcat](https://img.shields.io/badge/Tomcat-10.1-yellow?logo=apachetomcat)
![MySQL](https://img.shields.io/badge/MySQL-8.0-4479A1?logo=mysql&logoColor=white)
![WebRTC](https://img.shields.io/badge/WebRTC-Mesh-333333?logo=webrtc)
![CI](https://github.com/nikhilpatil-hub/connectly/actions/workflows/ci.yml/badge.svg)

**Connectly** is a production-styled, framework-free (**zero Spring Boot**) video conferencing, live chat, and collaborative whiteboard platform built with **Java 17, Jakarta Servlet 6.0, JSP 3.1 + JSTL 3.0, JDBC + HikariCP, Jakarta WebSocket 2.1, WebRTC, and MySQL 8.0** on **Apache Tomcat 10.1**.

---

## 🏗️ System Architecture

```mermaid
flowchart LR
    Browser["Browser Client<br/>(WebRTC + Canvas + JS)"]
    Tomcat["Apache Tomcat 10.1<br/>(Jakarta EE 10)"]
    Filters["Security & Auth Filters<br/>(Headers, UTF-8, Session)"]
    Servlets["Jakarta Servlets 6.0<br/>(Auth, Meet, Upload, CSV, ICS, Health)"]
    WS["Jakarta WebSocket 2.1<br/>(/ws/meet/{code})"]
    Pool["HikariCP Connection Pool<br/>(PreparedStatement DAOs)"]
    DB[("MySQL 8.0")]
    FS[("Local Upload Storage<br/>(UUID Filenames)")]

    Browser -->|"HTTP/HTTPS"| Tomcat
    Browser <-->|"WebSocket (SDP/ICE, Chat, Whiteboard, Waiting Room)"| WS
    Browser <-->|"Peer-to-Peer WebRTC Media"| Browser
    Tomcat --> Filters --> Servlets
    Servlets --> Pool --> DB
    WS --> Pool
    Servlets -->|"Allowlisted Multipart Files"| FS
```

---

## ✨ Key Features

### 🎥 Multi-User Video Conferencing (WebRTC)
- Modern `RTCPeerConnection` mesh (`addTrack` / `ontrack` / `replaceTrack`) with glare rollback & ICE candidate queuing
- Dynamic **Gallery Grid** & **Spotlight / Pin** layout switcher
- Pre-join **Lobby** with live camera/mic preview, toggle switches, and device selectors
- **Active Speaker** green border glow (Web Audio API `AnalyserNode`)
- **Screen Sharing** with seamless webcam restoration
- Local **`.webm` Meeting Recording** (`MediaRecorder` API)
- Graceful audio-only & listen-only fallback when camera/mic is unavailable
- Raise Hand, floating Emoji Reactions (`👍 👏 ❤️ 😂 🎉 😮`), Call Timer, and keyboard shortcuts (`M`, `V`, `W`, `C`, `P`, `H`, `S`)

### 🖌️ Real-Time Collaborative Whiteboard
- HTML5 Canvas overlay synced across all participants via Jakarta WebSocket 2.1
- Tools: **Pen, Line, Rectangle, Circle, Eraser**, color swatches + custom picker, brush size slider
- Normalized coordinates `(0..1)` so strokes align across different screen resolutions
- Shared **Undo**, **Clear Board**, **PNG Export**, and late-joiner snapshot sync

### 🚪 Waiting Room & Host Controls
- Enable/disable **Waiting Room** when creating/scheduling a meeting or live during a call
- Isolated thread-safe `pendingPeers` queue — waiting guests receive **zero** WebRTC signals, chat history, or whiteboard data until admitted
- Host **Waiting Room Queue** with **Admit**, **Deny**, and **Admit All** controls
- Host toolbar: Mute Participant, Mute All, Kick Participant, Lock/Unlock Room, End Meeting for All

### 💬 Persistent Chat, Private DMs & Secure File Sharing
- In-call **Everyone (Group Chat)** + **Private Direct Messages (DM)**
- Standalone **Team Chat Hub (`/chat`)** with multi-channel support & online presence list
- **Secure Multipart File & Image Sharing** (`@MultipartConfig`, 10 MB limit, inline image previews, document download cards)
- Typing indicators, quick emojis, unread badge (starts accurately at `0`), and saved **Transcripts** (`.txt` download)

### 📊 Exports, Scheduling & Operations
- **Attendance Report Export (`/attendance/{code}.csv`)** — SQL-joined log with join/leave times & durations
- **Calendar Invites (`/calendar/{code}.ics`)** — RFC 5545 one-click invite download for Google/Outlook/Apple Calendar
- **Health Endpoint (`/api/health`)** — live DB validity + HikariCP connection pool metrics
- **JUnit 5 Test Suite (18 tests)** — unit + H2 MySQL-mode DAO integration tests
- **GitHub Actions CI** — automated `mvn clean verify` & WAR artifact upload on every push/PR

---

## 🔒 Security & Engineering Highlights

| Area | Implementation |
|---|---|
| **Connection Pooling** | HikariCP pool with prepared statement caching & graceful shutdown via `@WebListener` (`AppLifecycleListener`) |
| **Authentication** | BCrypt password hashing (`jbcrypt`), `HttpSession` fixation protection (`changeSessionId()`), `HttpOnly` cookies |
| **SQL Injection** | 100% parameterized `PreparedStatement` inside `try-with-resources` across all DAOs |
| **XSS & Headers** | JSTL `<c:out>`, safe DOM `textContent` rendering, `X-Content-Type-Options: nosniff`, `X-Frame-Options: SAMEORIGIN`, `Referrer-Policy`, `Permissions-Policy` |
| **File Uploads** | Strict extension allowlist (blocks `.jsp`, `.html`, `.svg`, `.exe`, `.sh`), 10 MB cap, UUID filenames, canonical path-traversal check |
| **Exports & Redirects** | CSV formula-injection neutralization (`=`, `+`, `-`, `@` prefixed), open-redirect validation on post-login URLs |
| **Concurrency** | Thread-safe `ConcurrentHashMap` room registries & per-session synchronized WebSocket sends |

---

## 🚀 Quick Start

### Option 1: Docker Compose (Recommended — 1 Command)
```bash
git clone https://github.com/nikhilpatil-hub/connectly.git
cd connectly
docker compose up --build
```
Open **`http://localhost:8080/`** — MySQL 8.0 + `schema.sql` + Tomcat 10.1 start automatically with healthchecks and persistent volumes!

### Option 2: Manual Setup (Apache Tomcat 10.1 + MySQL 8)
**Prerequisites:** JDK 17+, Maven 3.8+, MySQL 8.x, **Apache Tomcat 10.1.x** *(use Tomcat 10.1 — Jakarta EE 10 — not Tomcat 9)*

1. Import database schema:
   ```bash
   mysql -u root -p < database/schema.sql
   ```
2. Update your MySQL password in `src/main/resources/config.properties` (or override via `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` environment variables).
3. Run tests and build WAR:
   ```bash
   mvn clean verify
   ```
4. Copy `target/connectly.war` into `<TOMCAT_10_1>/webapps/ROOT.war` and start Tomcat 10.1.
5. Open **`http://localhost:8080/`**

**Demo Login Accounts:**
- `demo` / `demo1234` (Host of sample meetings & `project-demo` Waiting Room)
- `rahul` / `demo1234`
- `priya` / `demo1234`

---

## 🔌 Key Endpoints

| Method | Path | Purpose |
|---|---|---|
| `GET` | `/` | Landing page with guest join bar |
| `GET/POST` | `/login`, `/register`, `/logout` | BCrypt auth & session management |
| `GET` | `/home` | Dashboard, stats & upcoming meetings |
| `POST` | `/meetings/create`, `/meetings/schedule`, `/meetings/delete` | Instant & scheduled meetings (passcode + Waiting Room) |
| `GET/POST` | `/lobby/{code}` | Pre-join camera/mic preview & device picker |
| `GET` | `/meet/{code}` | Full WebRTC video studio, chat, whiteboard & host controls |
| `WS` | `/ws/meet/{code}` | Jakarta WebSocket 2.1 signaling, chat, whiteboard & waiting room |
| `GET` | `/chat?room={code}` | Standalone multi-channel Team Chat Hub |
| `POST` | `/api/upload-attachment` | Secure multipart file/image upload (max 10 MB) |
| `GET` | `/api/attachment/{storedName}` | Path-traversal-safe attachment download/preview |
| `GET` | `/attendance/{code}.csv` | Formula-safe attendance CSV export |
| `GET` | `/calendar/{code}.ics` | RFC 5545 calendar invite download |
| `GET` | `/transcript/{code}?download=1` | Saved chat transcript viewer & `.txt` download |
| `GET` | `/api/health` | Service health & HikariCP pool metrics JSON |

---

## 📄 Sample Resume Bullet Points

- **Connectly — Video Conferencing & Collaboration Platform** *(Java 17, Jakarta Servlet 6.0, JSP 3.1, JDBC, HikariCP, WebSocket 2.1, WebRTC, MySQL 8, Tomcat 10.1, Docker)*
  - Architected a framework-free (no Spring Boot) video conferencing platform featuring multi-user WebRTC mesh calls, screen sharing, active speaker detection, and local WebM recording.
  - Built real-time group/DM chat, a collaborative normalized-coordinate HTML5 whiteboard, and an isolated host-approved **Waiting Room** queue over **Jakarta WebSocket 2.1** using thread-safe room registries.
  - Implemented **HikariCP** connection pooling, BCrypt auth, prepared-statement DAOs, **secure multipart file uploads** (MIME/extension allowlist, UUID storage, path-traversal defense), formula-safe CSV attendance exports, and RFC 5545 `.ics` invites.
  - Added **18 JUnit 5 unit & H2 integration tests**, containerized **Tomcat 10.1 + MySQL 8** via Docker Compose, and automated builds/tests with **GitHub Actions CI**.
