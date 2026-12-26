<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <jsp:include page="/WEB-INF/views/includes/head.jsp"/>
    <title>Dashboard — Connectly</title>
</head>
<body>
<jsp:include page="/WEB-INF/views/includes/navbar.jsp">
    <jsp:param name="active" value="home"/>
</jsp:include>
<jsp:include page="/WEB-INF/views/includes/flash.jsp"/>

<main class="page-container">
    <div class="page-header">
        <div>
            <h1>Namaste, <c:out value="${currentUserName}"/> 👋</h1>
            <p>Start an instant video call, join with a code, schedule meetings, or chat with your team.</p>
        </div>
        <button class="btn btn-primary" onclick="openModal('newMeetingModal')">
            <i class="fa-solid fa-video"></i> New Instant Meeting
        </button>
    </div>

    <c:if test="${not empty dashboardError}">
        <div class="auth-error" style="margin-bottom:20px;"><c:out value="${dashboardError}"/></div>
    </c:if>

    <!-- Stats -->
    <div class="stats-grid">
        <div class="stat-card">
            <div class="stat-icon" style="background: rgba(249,115,22,0.16); color: var(--accent);"><i class="fa-solid fa-crown"></i></div>
            <div><div class="stat-value">${statHosted}</div><div class="stat-label">Meetings Hosted</div></div>
        </div>
        <div class="stat-card">
            <div class="stat-icon" style="background: rgba(59,130,246,0.16); color: #60a5fa;"><i class="fa-solid fa-phone-volume"></i></div>
            <div><div class="stat-value">${statJoined}</div><div class="stat-label">Calls Joined</div></div>
        </div>
        <div class="stat-card">
            <div class="stat-icon" style="background: rgba(16,185,129,0.16); color: #34d399;"><i class="fa-solid fa-calendar-check"></i></div>
            <div><div class="stat-value">${statUpcoming}</div><div class="stat-label">Scheduled</div></div>
        </div>
        <div class="stat-card">
            <div class="stat-icon" style="background: rgba(139,92,246,0.16); color: #a78bfa;"><i class="fa-solid fa-message"></i></div>
            <div><div class="stat-value">${statMessages}</div><div class="stat-label">Messages Sent</div></div>
        </div>
    </div>

    <div class="dashboard-grid">
        <!-- Left column -->
        <div>
            <div class="quick-actions">
                <button class="action-tile orange" onclick="openModal('newMeetingModal')">
                    <div class="action-tile-icon"><i class="fa-solid fa-video"></i></div>
                    <div>
                        <h3>New Meeting</h3>
                        <p>Start an instant call right now</p>
                    </div>
                </button>
                <button class="action-tile blue" onclick="openModal('joinMeetingModal')">
                    <div class="action-tile-icon"><i class="fa-solid fa-plus"></i></div>
                    <div>
                        <h3>Join Meeting</h3>
                        <p>Via code or invite link</p>
                    </div>
                </button>
                <button class="action-tile green" onclick="openModal('scheduleModal')">
                    <div class="action-tile-icon"><i class="fa-solid fa-calendar-plus"></i></div>
                    <div>
                        <h3>Schedule</h3>
                        <p>Plan upcoming meetings</p>
                    </div>
                </button>
                <a class="action-tile purple" href="${pageContext.request.contextPath}/chat">
                    <div class="action-tile-icon"><i class="fa-solid fa-comments"></i></div>
                    <div>
                        <h3>Team Chat</h3>
                        <p>Real-time rooms &amp; history</p>
                    </div>
                </a>
            </div>

            <!-- Join inline bar -->
            <div class="card" style="margin-bottom:22px;">
                <h3 style="margin:0 0 12px; font-size:1rem;">Quick Join</h3>
                <form action="${pageContext.request.contextPath}/join" method="post" style="display:flex; gap:10px;">
                    <input class="form-control" type="text" name="code" placeholder="Paste meeting code (e.g. welcome-room) or full URL" required>
                    <button type="submit" class="btn btn-blue"><i class="fa-solid fa-arrow-right"></i> Join</button>
                </form>
            </div>

            <!-- Recent History -->
            <div class="card">
                <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:14px;">
                    <h3 style="margin:0; font-size:1rem;">Recent Activity</h3>
                    <a href="${pageContext.request.contextPath}/history" class="btn btn-ghost btn-sm">View All</a>
                </div>
                <c:choose>
                    <c:when test="${not empty recentHistory}">
                        <div class="meeting-list">
                            <c:forEach var="h" items="${recentHistory}">
                                <div class="meeting-item">
                                    <div>
                                        <div class="meeting-item-title"><c:out value="${h.meetingTitle}"/></div>
                                        <div class="meeting-item-meta">
                                            <span class="code-pill"><c:out value="${h.meetingCode}"/></span>
                                            <span class="badge ${h.role eq 'HOST' ? 'badge-host' : 'badge-participant'}">${h.role}</span>
                                            <span><fmt:formatDate value="${h.joinedAt}" pattern="dd MMM, hh:mm a"/></span>
                                            <span><i class="fa-regular fa-clock"></i> ${h.formattedDuration}</span>
                                        </div>
                                    </div>
                                    <div style="display:flex; gap:6px;">
                                        <a href="${pageContext.request.contextPath}/transcript/${h.meetingCode}" class="btn btn-ghost btn-sm" title="View Chat">
                                            <i class="fa-regular fa-message"></i> ${h.messageCount}
                                        </a>
                                        <a href="${pageContext.request.contextPath}/lobby/${h.meetingCode}" class="btn btn-secondary btn-sm">Rejoin</a>
                                    </div>
                                </div>
                            </c:forEach>
                        </div>
                    </c:when>
                    <c:otherwise>
                        <div class="empty-state">
                            <i class="fa-solid fa-clock-rotate-left"></i>
                            <p>No meetings yet. Start your first call above!</p>
                        </div>
                    </c:otherwise>
                </c:choose>
            </div>
        </div>

        <!-- Right column: Upcoming Scheduled Meetings -->
        <div class="card">
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:14px;">
                <h3 style="margin:0; font-size:1.05rem;"><i class="fa-regular fa-calendar" style="color:var(--accent); margin-right:6px;"></i> Upcoming Meetings</h3>
                <button class="btn btn-ghost btn-sm" onclick="openModal('scheduleModal')">+ Schedule</button>
            </div>
            <c:choose>
                <c:when test="${not empty upcomingMeetings}">
                    <div class="meeting-list">
                        <c:forEach var="m" items="${upcomingMeetings}">
                            <div class="meeting-item" style="flex-direction:column; align-items:stretch;">
                                <div style="display:flex; justify-content:space-between; align-items:flex-start; gap:10px;">
                                    <div>
                                        <div class="meeting-item-title"><c:out value="${m.title}"/></div>
                                        <div class="meeting-item-meta">
                                            <span class="code-pill"><c:out value="${m.meetingCode}"/></span>
                                            <span><i class="fa-regular fa-calendar"></i> <fmt:formatDate value="${m.scheduledAt}" pattern="dd MMM yyyy, hh:mm a"/></span>
                                            <c:if test="${m.passcodeProtected}"><span class="badge badge-lock"><i class="fa-solid fa-key"></i> Passcode</span></c:if>
                                            <c:if test="${m.waitingRoom}"><span class="badge badge-participant"><i class="fa-solid fa-door-open"></i> Waiting Room</span></c:if>
                                            <c:if test="${liveCounts[m.meetingCode] > 0}">
                                                <span class="badge badge-live">${liveCounts[m.meetingCode]} Live</span>
                                            </c:if>
                                        </div>
                                    </div>
                                    <form action="${pageContext.request.contextPath}/meetings/delete" method="post" onsubmit="return confirm('Delete this scheduled meeting?');">
                                        <input type="hidden" name="meetingId" value="${m.id}">
                                        <button type="submit" class="btn btn-danger btn-sm" title="Delete"><i class="fa-solid fa-trash"></i></button>
                                    </form>
                                </div>
                                <c:if test="${not empty m.description}">
                                    <div style="font-size:0.84rem; color:var(--text-muted);"><c:out value="${m.description}"/></div>
                                </c:if>
                                <div style="display:flex; gap:8px; margin-top:4px; flex-wrap:wrap;">
                                    <a href="${pageContext.request.contextPath}/lobby/${m.meetingCode}" class="btn btn-primary btn-sm" style="flex:1;">
                                        <i class="fa-solid fa-video"></i> Start / Join
                                    </a>
                                    <button type="button" class="btn btn-secondary btn-sm"
                                            onclick="copyInvite('${pageContext.request.contextPath}/lobby/${m.meetingCode}')">
                                        <i class="fa-regular fa-copy"></i> Copy Link
                                    </button>
                                    <a href="${pageContext.request.contextPath}/calendar/${m.meetingCode}.ics" class="btn btn-ghost btn-sm" title="Add to Calendar (.ics)">
                                        <i class="fa-regular fa-calendar-plus"></i>
                                    </a>
                                    <a href="${pageContext.request.contextPath}/chat?room=${m.meetingCode}" class="btn btn-ghost btn-sm" title="Open Room Chat">
                                        <i class="fa-regular fa-comments"></i>
                                    </a>
                                </div>
                            </div>
                        </c:forEach>
                    </div>
                </c:when>
                <c:otherwise>
                    <div class="empty-state">
                        <i class="fa-regular fa-calendar"></i>
                        <p>No upcoming meetings scheduled.</p>
                    </div>
                </c:otherwise>
            </c:choose>
        </div>
    </div>
</main>

<!-- New Instant Meeting Modal -->
<div class="modal-backdrop" id="newMeetingModal">
    <div class="modal-card">
        <div class="modal-header">
            <h2>Start Instant Meeting</h2>
            <button class="modal-close" onclick="closeModal('newMeetingModal')">&times;</button>
        </div>
        <form action="${pageContext.request.contextPath}/meetings/create" method="post">
            <div class="form-group">
                <label class="form-label">Meeting Title</label>
                <input class="form-control" type="text" name="title" placeholder="e.g. Sprint Planning Call" value="Instant Meeting">
            </div>
            <div class="form-group">
                <label class="form-label">Passcode (Optional)</label>
                <input class="form-control" type="text" name="passcode" placeholder="Leave blank for open room">
            </div>
            <div class="form-group" style="display:flex; align-items:center; gap:10px;">
                <input type="checkbox" id="instantWaitingRoom" name="waitingRoom" style="width:17px; height:17px;">
                <label for="instantWaitingRoom" style="font-size:0.88rem; cursor:pointer;">Enable Waiting Room (host approves each guest)</label>
            </div>
            <div style="display:flex; justify-content:flex-end; gap:8px;">
                <button type="button" class="btn btn-ghost" onclick="closeModal('newMeetingModal')">Cancel</button>
                <button type="submit" class="btn btn-primary"><i class="fa-solid fa-video"></i> Launch Room</button>
            </div>
        </form>
    </div>
</div>

<!-- Join Meeting Modal -->
<div class="modal-backdrop" id="joinMeetingModal">
    <div class="modal-card">
        <div class="modal-header">
            <h2>Join a Meeting</h2>
            <button class="modal-close" onclick="closeModal('joinMeetingModal')">&times;</button>
        </div>
        <form action="${pageContext.request.contextPath}/join" method="post">
            <div class="form-group">
                <label class="form-label">Meeting Code or Invite URL</label>
                <input class="form-control" type="text" name="code" placeholder="e.g. abc-defg-hij or welcome-room" required>
            </div>
            <div style="display:flex; justify-content:flex-end; gap:8px;">
                <button type="button" class="btn btn-ghost" onclick="closeModal('joinMeetingModal')">Cancel</button>
                <button type="submit" class="btn btn-blue">Continue to Lobby</button>
            </div>
        </form>
    </div>
</div>

<!-- Schedule Meeting Modal -->
<div class="modal-backdrop" id="scheduleModal">
    <div class="modal-card">
        <div class="modal-header">
            <h2>Schedule Meeting</h2>
            <button class="modal-close" onclick="closeModal('scheduleModal')">&times;</button>
        </div>
        <form action="${pageContext.request.contextPath}/meetings/schedule" method="post">
            <div class="form-group">
                <label class="form-label">Meeting Title *</label>
                <input class="form-control" type="text" name="title" placeholder="e.g. Weekly Team Sync" required>
            </div>
            <div class="form-group">
                <label class="form-label">Date &amp; Time</label>
                <input class="form-control" type="datetime-local" name="scheduledAt">
            </div>
            <div class="form-group">
                <label class="form-label">Description / Agenda</label>
                <textarea class="form-control" name="description" placeholder="Topics to discuss..."></textarea>
            </div>
            <div class="form-group">
                <label class="form-label">Passcode (Optional)</label>
                <input class="form-control" type="text" name="passcode" placeholder="Protect meeting with a passcode">
            </div>
            <div class="form-group" style="display:flex; align-items:center; gap:10px;">
                <input type="checkbox" id="scheduleWaitingRoom" name="waitingRoom" style="width:17px; height:17px;">
                <label for="scheduleWaitingRoom" style="font-size:0.88rem; cursor:pointer;">Enable Waiting Room</label>
            </div>
            <div style="display:flex; justify-content:flex-end; gap:8px;">
                <button type="button" class="btn btn-ghost" onclick="closeModal('scheduleModal')">Cancel</button>
                <button type="submit" class="btn btn-primary">Schedule</button>
            </div>
        </form>
    </div>
</div>

<script src="${pageContext.request.contextPath}/js/app.js"></script>
</body>
</html>
