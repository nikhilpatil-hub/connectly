<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <jsp:include page="/WEB-INF/views/includes/head.jsp"/>
    <title>Connectly — Video Conferencing & Live Chat (Classic Java)</title>
</head>
<body>
<div class="landing-wrap">
    <jsp:include page="/WEB-INF/views/includes/navbar.jsp"/>
    <jsp:include page="/WEB-INF/views/includes/flash.jsp"/>

    <main class="landing-hero">
        <div>
            <div class="hero-badge">
                <i class="fa-brands fa-java"></i>
                Pure Classic Java: JDBC &bull; Servlet &bull; JSP &bull; WebSocket &bull; WebRTC
            </div>
            <h1 class="hero-title">
                <span>Connect</span> with your team &amp; loved ones anywhere.
            </h1>
            <p class="hero-sub">
                A complete, Zoom-ready video conferencing &amp; real-time chat platform rebuilt from scratch
                without Spring Boot — featuring HD video calls, screen sharing, persistent chat, direct messages,
                meeting scheduling, host controls, and downloadable transcripts.
            </p>

            <div class="hero-actions">
                <c:choose>
                    <c:when test="${isLoggedIn}">
                        <a class="btn btn-primary btn-lg" href="${pageContext.request.contextPath}/home">
                            <i class="fa-solid fa-gauge-high"></i> Open Dashboard
                        </a>
                        <a class="btn btn-secondary btn-lg" href="${pageContext.request.contextPath}/chat">
                            <i class="fa-solid fa-comments"></i> Open Team Chat
                        </a>
                    </c:when>
                    <c:otherwise>
                        <a class="btn btn-primary btn-lg" href="${pageContext.request.contextPath}/auth?mode=register">
                            <i class="fa-solid fa-rocket"></i> Get Started Free
                        </a>
                        <a class="btn btn-secondary btn-lg" href="${pageContext.request.contextPath}/lobby/${randomCode}">
                            <i class="fa-solid fa-video"></i> Instant Guest Room
                        </a>
                    </c:otherwise>
                </c:choose>
            </div>

            <form class="guest-join-bar" action="${pageContext.request.contextPath}/join" method="post">
                <input type="text" name="code" placeholder="Enter meeting code or paste invite link..." required>
                <button type="submit" class="btn btn-blue">
                    <i class="fa-solid fa-right-to-bracket"></i> Join
                </button>
            </form>
        </div>

        <div class="hero-visual">
            <img src="${pageContext.request.contextPath}/images/mobile.png" alt="Connectly preview">
        </div>
    </main>

    <section class="features-section">
        <div class="features-grid">
            <div class="feature-card">
                <div class="feature-icon"><i class="fa-solid fa-video"></i></div>
                <h3>Multi-User HD Video &amp; Audio</h3>
                <p>Peer-to-peer WebRTC mesh with dynamic gallery &amp; spotlight layouts, active speaker glow, and mic/cam device switching.</p>
            </div>
            <div class="feature-card">
                <div class="feature-icon" style="background: rgba(59,130,246,0.16); color: #60a5fa;"><i class="fa-solid fa-comments"></i></div>
                <h3>Live Group Chat &amp; Private DMs</h3>
                <p>Real-time messaging via Jakarta WebSockets 2.1 with typing indicators, emojis, private messages, and MySQL JDBC persistence.</p>
            </div>
            <div class="feature-card">
                <div class="feature-icon" style="background: rgba(16,185,129,0.16); color: #34d399;"><i class="fa-solid fa-display"></i></div>
                <h3>Screen Share &amp; Recording</h3>
                <p>One-click screen sharing with smooth camera restore, plus local WebM meeting recording directly from your browser.</p>
            </div>
            <div class="feature-card">
                <div class="feature-icon" style="background: rgba(139,92,246,0.16); color: #a78bfa;"><i class="fa-solid fa-shield-halved"></i></div>
                <h3>Host Controls &amp; Security</h3>
                <p>Optional meeting passcodes, room lock, mute all, kick participants, end meeting for all, and BCrypt-hashed accounts.</p>
            </div>
        </div>
    </section>
</div>
<script src="${pageContext.request.contextPath}/js/app.js"></script>
</body>
</html>
