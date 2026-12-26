<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <jsp:include page="/WEB-INF/views/includes/head.jsp"/>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/auth.css">
    <title>Sign In / Register — Connectly</title>
</head>
<body>
<jsp:include page="/WEB-INF/views/includes/flash.jsp"/>

<div class="auth-page">
    <div class="auth-visual">
        <a class="brand" href="${pageContext.request.contextPath}/">
            <div class="brand-icon"><i class="fa-solid fa-video"></i></div>
            <span>Connect<em>ly</em></span>
        </a>

        <div>
            <h2>Classic Java meets <span>modern video meetings.</span></h2>
            <p>
                Built cleanly with Jakarta Servlets 6.0 (Tomcat 10.1), JSP + JSTL, JDBC (MySQL), Jakarta WebSockets 2.1,
                and WebRTC — zero Spring Boot bloat.
            </p>
            <div class="auth-perks">
                <div class="auth-perk"><i class="fa-solid fa-check"></i> Create &amp; schedule meetings with optional passcodes</div>
                <div class="auth-perk"><i class="fa-solid fa-check"></i> Real-time group chat, DMs &amp; standalone Team Chat hub</div>
                <div class="auth-perk"><i class="fa-solid fa-check"></i> Full meeting history with downloadable chat transcripts</div>
            </div>
        </div>

        <div style="font-size: 0.82rem; color: var(--text-muted);">
            <a href="${pageContext.request.contextPath}/lobby/welcome-room" style="color: #fdba74; font-weight: 600;">
                <i class="fa-solid fa-arrow-right"></i> Or jump straight into the Demo Meeting as a Guest
            </a>
        </div>
    </div>

    <div class="auth-panel">
        <div class="auth-card">
            <div class="auth-tabs">
                <button type="button" class="auth-tab ${authMode ne 'register' ? 'active' : ''}" data-tab="login">Sign In</button>
                <button type="button" class="auth-tab ${authMode eq 'register' ? 'active' : ''}" data-tab="register">Register</button>
            </div>

            <c:if test="${not empty authError}">
                <div class="auth-error"><i class="fa-solid fa-triangle-exclamation"></i> <c:out value="${authError}"/></div>
            </c:if>

            <!-- Login Form -->
            <form id="loginForm" action="${pageContext.request.contextPath}/login" method="post"
                  style="${authMode eq 'register' ? 'display:none;' : ''}">
                <input type="hidden" name="action" value="login">
                <div class="form-group">
                    <label class="form-label" for="loginUsername">Username or Email</label>
                    <input class="form-control" type="text" id="loginUsername" name="username"
                           value="<c:out value='${prevUsername}'/>" placeholder="e.g. demo" required autofocus>
                </div>
                <div class="form-group">
                    <label class="form-label" for="loginPassword">Password</label>
                    <input class="form-control" type="password" id="loginPassword" name="password"
                           placeholder="Enter password" required>
                </div>
                <button type="submit" class="btn btn-primary" style="width:100%; padding:12px;">
                    <i class="fa-solid fa-right-to-bracket"></i> Sign In
                </button>

                <div class="demo-box">
                    <div>
                        <strong>Demo Account:</strong><br>
                        <code>demo</code> / <code>demo1234</code>
                    </div>
                    <button type="button" onclick="fillDemo()">Use Demo</button>
                </div>
            </form>

            <!-- Register Form -->
            <form id="registerForm" action="${pageContext.request.contextPath}/register" method="post"
                  style="${authMode ne 'register' ? 'display:none;' : ''}">
                <input type="hidden" name="action" value="register">
                <div class="form-group">
                    <label class="form-label" for="regName">Full Name</label>
                    <input class="form-control" type="text" id="regName" name="name"
                           value="<c:out value='${prevName}'/>" placeholder="e.g. Aarav Patel" required>
                </div>
                <div class="form-group">
                    <label class="form-label" for="regUsername">Username</label>
                    <input class="form-control" type="text" id="regUsername" name="username"
                           value="<c:out value='${prevUsername}'/>" placeholder="e.g. aarav_p" required>
                </div>
                <div class="form-group">
                    <label class="form-label" for="regEmail">Email Address</label>
                    <input class="form-control" type="email" id="regEmail" name="email"
                           value="<c:out value='${prevEmail}'/>" placeholder="you@example.com" required>
                </div>
                <div class="form-group">
                    <label class="form-label" for="regPassword">Password</label>
                    <input class="form-control" type="password" id="regPassword" name="password"
                           placeholder="At least 6 characters" minlength="6" required>
                </div>
                <button type="submit" class="btn btn-primary" style="width:100%; padding:12px;">
                    <i class="fa-solid fa-user-plus"></i> Create Account
                </button>
            </form>
        </div>
    </div>
</div>

<script src="${pageContext.request.contextPath}/js/app.js"></script>
<script>
document.querySelectorAll('.auth-tab').forEach(btn => {
    btn.addEventListener('click', () => {
        const mode = btn.dataset.tab;
        document.querySelectorAll('.auth-tab').forEach(b => b.classList.toggle('active', b === btn));
        document.getElementById('loginForm').style.display = mode === 'login' ? '' : 'none';
        document.getElementById('registerForm').style.display = mode === 'register' ? '' : 'none';
    });
});
function fillDemo() {
    document.getElementById('loginUsername').value = 'demo';
    document.getElementById('loginPassword').value = 'demo1234';
}
</script>
</body>
</html>
