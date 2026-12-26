<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <jsp:include page="/WEB-INF/views/includes/head.jsp"/>
    <title>Lobby: <c:out value="${meeting.title}"/> — Connectly</title>
</head>
<body>
<jsp:include page="/WEB-INF/views/includes/navbar.jsp"/>
<jsp:include page="/WEB-INF/views/includes/flash.jsp"/>

<main class="lobby-wrap">
    <div>
        <div class="lobby-preview">
            <video id="lobbyVideo" autoplay muted playsinline></video>
            <div class="lobby-avatar-overlay" id="lobbyAvatarOverlay">
                <div class="tile-avatar-circle" id="lobbyAvatarCircle"
                     style="background: ${isLoggedIn ? currentUserColor : '#f97316'};">
                    <c:choose>
                        <c:when test="${isLoggedIn}"><c:out value="${currentUserInitials}"/></c:when>
                        <c:otherwise>G</c:otherwise>
                    </c:choose>
                </div>
                <span id="lobbyCamStatus" style="color:var(--text-muted); font-size:0.9rem;">Checking camera...</span>
            </div>
            <div class="lobby-controls">
                <button type="button" class="circle-btn" id="lobbyMicBtn" title="Toggle Microphone">
                    <i class="fa-solid fa-microphone"></i>
                </button>
                <button type="button" class="circle-btn" id="lobbyCamBtn" title="Toggle Camera">
                    <i class="fa-solid fa-video"></i>
                </button>
            </div>
        </div>

        <div style="display:grid; grid-template-columns:1fr 1fr; gap:12px; margin-top:14px;">
            <div>
                <label class="form-label" style="font-size:0.78rem;"><i class="fa-solid fa-microphone"></i> Microphone</label>
                <select class="form-control" id="lobbyMicSelect" style="padding:9px 12px; font-size:0.85rem;">
                    <option value="">Default Microphone</option>
                </select>
            </div>
            <div>
                <label class="form-label" style="font-size:0.78rem;"><i class="fa-solid fa-video"></i> Camera</label>
                <select class="form-control" id="lobbyCamSelect" style="padding:9px 12px; font-size:0.85rem;">
                    <option value="">Default Camera</option>
                </select>
            </div>
        </div>
    </div>

    <div class="card">
        <div style="display:flex; align-items:center; justify-content:space-between; gap:8px; margin-bottom:8px;">
            <span class="code-pill"><c:out value="${meetingCode}"/></span>
            <c:choose>
                <c:when test="${activeParticipants > 0}">
                    <span class="badge badge-live">${activeParticipants} in room</span>
                </c:when>
                <c:otherwise>
                    <span class="badge badge-participant">Ready to start</span>
                </c:otherwise>
            </c:choose>
        </div>

        <h1 style="margin:6px 0 4px; font-size:1.55rem;"><c:out value="${meeting.title}"/></h1>
        <p style="margin:0 0 18px; color:var(--text-muted); font-size:0.9rem;">
            <c:choose>
                <c:when test="${not empty meeting.description}"><c:out value="${meeting.description}"/></c:when>
                <c:otherwise>Set up your audio &amp; video before joining the room.</c:otherwise>
            </c:choose>
        </p>

        <c:if test="${meeting.locked and not isHost}">
            <div class="auth-error"><i class="fa-solid fa-lock"></i> This meeting is currently locked by the host.</div>
        </c:if>

        <form action="${pageContext.request.contextPath}/lobby/${meetingCode}" method="post" id="lobbyForm">
            <input type="hidden" name="camOn" id="camOnInput" value="true">
            <input type="hidden" name="micOn" id="micOnInput" value="true">
            <input type="hidden" name="camDevice" id="camDeviceInput" value="">
            <input type="hidden" name="micDevice" id="micDeviceInput" value="">

            <div class="form-group">
                <label class="form-label" for="displayName">Your Display Name</label>
                <input class="form-control" type="text" id="displayName" name="displayName"
                       value="<c:out value='${prefillName}'/>" placeholder="Enter your name" required maxlength="60">
            </div>

            <c:if test="${meeting.passcodeProtected and not isHost}">
                <div class="form-group">
                    <label class="form-label" for="passcode"><i class="fa-solid fa-key"></i> Meeting Passcode</label>
                    <input class="form-control" type="password" id="passcode" name="passcode" placeholder="Enter passcode" required>
                </div>
            </c:if>

            <button type="submit" class="btn btn-primary btn-lg" style="width:100%; margin-bottom:10px;">
                <i class="fa-solid fa-right-to-bracket"></i> Join Meeting Now
            </button>
        </form>

        <div style="display:flex; gap:8px;">
            <button type="button" class="btn btn-secondary btn-sm" style="flex:1;"
                    onclick="copyInvite('${pageContext.request.contextPath}/lobby/${meetingCode}')">
                <i class="fa-regular fa-copy"></i> Copy Invite Link
            </button>
            <a href="${pageContext.request.contextPath}/chat?room=${meetingCode}" class="btn btn-ghost btn-sm" style="flex:1;">
                <i class="fa-regular fa-comments"></i> Chat Only
            </a>
        </div>
    </div>
</main>

<script src="${pageContext.request.contextPath}/js/app.js"></script>
<script src="${pageContext.request.contextPath}/js/lobby.js"></script>
</body>
</html>
