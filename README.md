# Connectly — Video Conferencing & Live Chat Platform (Classic Java / Tomcat 10.1)

Pure **Classic Java Full Stack** video conferencing & real-time chat platform — **NO Spring Boot!**

Built with:
- **Jakarta Servlets 6.0** (`jakarta.servlet` — **Apache Tomcat 10.1.x**)
- **JSP 3.1 + JSTL 3.0** (modern dark responsive UI)
- **JDBC** (`PreparedStatement`, `try-with-resources`, SQL-injection safe)
- **DAO Pattern** (`UserDAO`, `MeetingDAO`, `MessageDAO`)
- **Servlet Filters** (`EncodingFilter`, `FlashAndUserFilter`, `AuthFilter`)
- **Jakarta WebSocket 2.1** (`jakarta.websocket` — built directly into Tomcat 10.1!)
- **WebRTC Mesh** (peer-to-peer multi-user video, audio & screen sharing)
- **MySQL 8.x** database
- **BCrypt** password hashing (`jbcrypt`)
- **Gson** JSON serialization

---

## 🔑 Credentials Kahan Dalne Hain?

Sirf **EK file** edit karni hai:

```
src/main/resources/config.properties
```

Apna MySQL password dalein:

```properties
db.driver=com.mysql.cj.jdbc.Driver
db.url=jdbc:mysql://localhost:3306/connectly?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&characterEncoding=UTF-8
db.username=root
db.password=YOUR_MYSQL_PASSWORD_HERE
```

> **Tip:** Environment variables (`DB_DRIVER`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`) bhi `config.properties` ko override kar sakte hain. Remote internet calls ke liye optional TURN settings (`webrtc.turn_url`, `webrtc.turn_username`, `webrtc.turn_credential`) isi file me add kar sakte hain.

---

## 🚀 Setup & Run Kaise Karein (Step-by-Step)

### Prerequisites
- **JDK 11 or higher** (JDK 11 / 17 / 21 supported — Tomcat 10.1 recommends JDK 11/17/21)
- **Apache Maven 3.6+**
- **MySQL 8.x** (running on `localhost:3306`)
- **Apache Tomcat 10.1.x** *(IMPORTANT: Ye project `jakarta.servlet` + `jakarta.websocket` use karta hai — isliye **Tomcat 10.1** use karein, Tomcat 9 nahi!)*

### Step 1: MySQL Database Setup
MySQL Workbench ya terminal se `database/schema.sql` import karein:

```bash
mysql -u root -p < database/schema.sql
```

Isse:
- `connectly` database aur saare 4 tables (`users`, `meetings`, `meeting_history`, `messages`) ban jayenge.
- Demo users, default channels (`lobby-chat`, `welcome-room`, `team-standup`, `project-demo`) aur sample chat messages insert ho jayenge.

> **Auto-Init:** Agar `connectly` database empty hai aur `db.auto_init=true` hai, to app pehli request par bhi tables aur demo accounts automatically create kar degi.

**Demo Login Accounts:**
- **Username:** `demo` | **Password:** `demo1234`
- **Username:** `rahul` | **Password:** `demo1234`
- **Username:** `priya` | **Password:** `demo1234`

### Step 2: Build WAR (Maven)
```bash
mvn clean package
```
Output: `target/connectly.war`

### Step 3: Deploy on Apache Tomcat 10.1
1. `target/connectly.war` ko `<TOMCAT_10_1>/webapps/` me copy karein (ya direct root URL ke liye naam `ROOT.war` rakh dein).
2. Tomcat 10.1 start karein:
   - Windows: `<TOMCAT_10_1>\bin\startup.bat`
   - Linux/Mac: `<TOMCAT_10_1>/bin/startup.sh`
3. Browser me open karein:
   - `http://localhost:8080/connectly/` (ya `http://localhost:8080/` agar `ROOT.war` rakha hai)

### Option B: Eclipse / IntelliJ IDEA
1. Import as **Existing Maven Project**
2. Server add karein: **Apache Tomcat v10.1**
3. Project deploy karke **Run on Server** karein!

---

## 📁 Project Structure

| Layer | Path |
|---|---|
| Database Schema (MySQL 8.x) | `database/schema.sql` |
| Configuration | `src/main/resources/config.properties` |
| Models (POJOs) | `src/main/java/com/connectly/model/` |
| JDBC DAOs | `src/main/java/com/connectly/dao/` |
| Utilities (`DBConnection`, `PasswordUtil`, etc.) | `src/main/java/com/connectly/util/` |
| Servlet Filters | `src/main/java/com/connectly/filter/` |
| Jakarta WebSocket 2.1 Server | `src/main/java/com/connectly/websocket/` |
| Jakarta Servlets 6.0 | `src/main/java/com/connectly/servlet/` |
| JSP Views + JSTL 3.0 | `src/main/webapp/WEB-INF/views/` |
| Deployment Descriptor (Web App 6.0) | `src/main/webapp/WEB-INF/web.xml` |
| CSS & WebRTC/WebSocket JS | `src/main/webapp/css/`, `src/main/webapp/js/` |

---

## ✅ Complete Feature List

1. **Auth & Security**: Register, Login (username/email), Logout, BCrypt hashing, `HttpSession` fixation protection, Guest Join mode, Profile editing & Password change.
2. **Pre-Join Lobby**: Live camera & mic preview, mute/cam toggle before joining, camera/mic device selector, optional meeting passcode prompt.
3. **Multi-User Video Conferencing (WebRTC)**:
   - Modern `addTrack` / `ontrack` / `replaceTrack`
   - Dynamic responsive Gallery Grid & Spotlight / Pin view
   - Active speaker green glow (Web Audio API)
   - Avatar initials placeholder when camera is off
   - Graceful audio-only & listen-only fallback if camera/mic is unavailable
   - Screen sharing with seamless camera restore
   - Local `.webm` meeting recording (`MediaRecorder` API)
   - Live call timer & Copy Invite Link button
   - Keyboard shortcuts (`M` mute, `V` video, `C` chat, `P` people, `H` hand, `S` share)
4. **Live Chat System (In-Call + Standalone Hub)**:
   - In-call **Everyone (Group Chat)** AND **Private Direct Messages (DM)**
   - **Standalone Team Chat Hub (`/chat`)** with multiple channels & Create Channel modal
   - Typing indicators, quick emojis, live unread badge (starts at **0**!), online users list
   - **Full MySQL JDBC Persistence**: chat history auto-loads on join/rejoin
   - **Saved Chat Transcripts (`/transcript/{code}`)** with one-click `.TXT` download
5. **Host Controls & Engagement**:
   - Raise Hand & live Floating Emoji Reactions (👍 👏 ❤️ 😂 🎉 😮)
   - Host toolbar: Mute Participant, Mute All, Remove/Kick Participant, Lock/Unlock Room, End Meeting for All
6. **Dashboard, Scheduling & History**:
   - Create Instant Meetings (auto-generated `xxx-xxxx-xxx` code)
   - Schedule Meetings with date/time, agenda & optional passcode
   - Full Meeting History with search, duration tracking, role badge, chat message count, rejoin & delete
