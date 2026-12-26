<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <jsp:include page="/WEB-INF/views/includes/head.jsp"/>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/chat.css">
    <title>Team Chat — Connectly</title>
</head>
<body style="overflow:hidden;">
<jsp:include page="/WEB-INF/views/includes/navbar.jsp">
    <jsp:param name="active" value="chat"/>
</jsp:include>
<jsp:include page="/WEB-INF/views/includes/flash.jsp"/>

<div class="chat-hub-layout" id="chatHubApp"
     data-context="${pageContext.request.contextPath}"
     data-room="${selectedRoomCode}"
     data-name="<c:out value='${chatDisplayName}'/>">

    <!-- Left: Channels Sidebar -->
    <aside class="chat-sidebar">
        <div class="chat-sidebar-head">
            <h2><i class="fa-solid fa-hashtag" style="color:var(--accent);"></i> Channels</h2>
            <button type="button" class="btn btn-primary btn-sm" style="padding:4px 9px;" onclick="openModal('newChannelModal')" title="New Channel">
                <i class="fa-solid fa-plus"></i>
            </button>
        </div>
        <div class="room-list">
            <c:forEach var="r" items="${rooms}">
                <a class="room-item ${r.meetingCode eq selectedRoomCode ? 'active' : ''}"
                   href="${pageContext.request.contextPath}/chat?room=${r.meetingCode}">
                    <div style="min-width:0;">
                        <div class="room-item-title"># <c:out value="${r.title}"/></div>
                        <div class="room-item-code"><c:out value="${r.meetingCode}"/> &bull; ${r.messageCount} msgs</div>
                    </div>
                    <c:if test="${onlineCounts[r.meetingCode] > 0}">
                        <span class="badge badge-live">${onlineCounts[r.meetingCode]}</span>
                    </c:if>
                </a>
            </c:forEach>
        </div>
    </aside>

    <!-- Center: Active Chat Stream -->
    <section class="chat-main">
        <div class="chat-main-header">
            <div>
                <h2># <c:out value="${not empty currentRoom ? currentRoom.title : selectedRoomCode}"/></h2>
                <p id="hubStatus">Connecting to live chat...</p>
            </div>
            <div style="display:flex; gap:8px;">
                <a href="${pageContext.request.contextPath}/transcript/${selectedRoomCode}?download=1" class="btn btn-ghost btn-sm" title="Download Transcript">
                    <i class="fa-solid fa-download"></i>
                </a>
                <a href="${pageContext.request.contextPath}/lobby/${selectedRoomCode}" class="btn btn-primary btn-sm">
                    <i class="fa-solid fa-video"></i> Start Video Call
                </a>
            </div>
        </div>

        <div class="hub-messages" id="hubMessages"></div>
        <div class="typing-indicator" id="hubTyping" style="padding:0 20px 6px;"></div>

        <div class="chat-composer" style="padding:12px 20px 16px;">
            <div class="emoji-strip">
                <button type="button" class="emoji-btn" data-hub-emoji="👍">👍</button>
                <button type="button" class="emoji-btn" data-hub-emoji="👋">👋</button>
                <button type="button" class="emoji-btn" data-hub-emoji="😄">😄</button>
                <button type="button" class="emoji-btn" data-hub-emoji="❤️">❤️</button>
                <button type="button" class="emoji-btn" data-hub-emoji="🚀">🚀</button>
                <button type="button" class="emoji-btn" data-hub-emoji="✅">✅</button>
            </div>
            <form class="chat-input-row" id="hubChatForm">
                <input type="file" id="hubFileInput" style="display:none;"
                       accept=".png,.jpg,.jpeg,.gif,.webp,.pdf,.txt,.csv,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.zip">
                <button type="button" class="btn btn-secondary" id="hubAttachBtn" title="Attach file or image (max 10 MB)">
                    <i class="fa-solid fa-paperclip"></i>
                </button>
                <input type="text" id="hubChatInput" placeholder="Message #${selectedRoomCode}..." autocomplete="off" maxlength="2000">
                <button type="submit" class="btn btn-primary"><i class="fa-solid fa-paper-plane"></i> Send</button>
            </form>
        </div>
    </section>

    <!-- Right: Online Users -->
    <aside class="chat-online-panel">
        <h3>Online Now (<span id="hubOnlineCount">0</span>)</h3>
        <div id="hubOnlineList"></div>
    </aside>
</div>

<!-- Create Channel Modal -->
<div class="modal-backdrop" id="newChannelModal">
    <div class="modal-card">
        <div class="modal-header">
            <h2>Create Chat Channel</h2>
            <button class="modal-close" onclick="closeModal('newChannelModal')">&times;</button>
        </div>
        <form action="${pageContext.request.contextPath}/chat/create" method="post">
            <div class="form-group">
                <label class="form-label">Channel Name</label>
                <input class="form-control" type="text" name="title" placeholder="e.g. Java Project Help" required>
            </div>
            <div class="form-group">
                <label class="form-label">Room Code (Optional)</label>
                <input class="form-control" type="text" name="roomCode" placeholder="e.g. java-help">
            </div>
            <div style="display:flex; justify-content:flex-end; gap:8px;">
                <button type="button" class="btn btn-ghost" onclick="closeModal('newChannelModal')">Cancel</button>
                <button type="submit" class="btn btn-primary">Create Channel</button>
            </div>
        </form>
    </div>
</div>

<script src="${pageContext.request.contextPath}/js/app.js"></script>
<script src="${pageContext.request.contextPath}/js/chat-hub.js"></script>
</body>
</html>
