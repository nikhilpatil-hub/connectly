<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <jsp:include page="/WEB-INF/views/includes/head.jsp"/>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/meeting.css">
    <title><c:out value="${meeting.title}"/> — Connectly</title>
</head>
<body style="overflow:hidden;">

<div class="meet-shell" id="meetShell"
     data-context="${pageContext.request.contextPath}"
     data-room="${meetingCode}"
     data-name="<c:out value='${prefillName}'/>"
     data-cam="${sessionScope.meetPrefCam != null ? sessionScope.meetPrefCam : true}"
     data-mic="${sessionScope.meetPrefMic != null ? sessionScope.meetPrefMic : true}"
     data-cam-device="<c:out value='${sessionScope.meetPrefCamDevice}'/>"
     data-mic-device="<c:out value='${sessionScope.meetPrefMicDevice}'/>"
     data-passcode="<c:out value='${sessionScope["meetPrefPasscode_".concat(meetingCode)]}'/>"
     data-logged-in="${isLoggedIn}">

    <!-- Top Bar -->
    <header class="meet-topbar">
        <div class="meet-title-wrap">
            <div class="brand-icon" style="width:32px; height:32px; font-size:0.85rem;">
                <i class="fa-solid fa-video"></i>
            </div>
            <div style="min-width:0;">
                <h1 id="meetTitle"><c:out value="${meeting.title}"/></h1>
                <div style="display:flex; align-items:center; gap:8px; font-size:0.74rem; color:var(--text-muted);">
                    <span class="code-pill" style="padding:1px 6px;"><c:out value="${meetingCode}"/></span>
                    <span id="connStatus">Connecting...</span>
                    <span id="lockBadge" class="badge badge-lock" style="display:none;"><i class="fa-solid fa-lock"></i> Locked</span>
                </div>
            </div>
        </div>

        <div class="meet-top-actions">
            <span class="rec-dot" id="recIndicator">REC</span>
            <span class="call-timer" id="callTimer">00:00</span>
            <button type="button" class="btn btn-secondary btn-sm" id="layoutToggleBtn" title="Switch Layout">
                <i class="fa-solid fa-table-cells-large"></i><span>Grid</span>
            </button>
            <button type="button" class="btn btn-secondary btn-sm"
                    onclick="copyInvite('${pageContext.request.contextPath}/lobby/${meetingCode}')" title="Copy Invite Link">
                <i class="fa-regular fa-copy"></i><span>Invite</span>
            </button>
        </div>
    </header>

    <!-- Main Area -->
    <div class="meet-body">
        <div class="video-stage">
            <div class="reactions-layer" id="reactionsLayer"></div>
            <div class="video-grid count-1" id="videoGrid">
                <!-- Local tile injected by webrtc-meet.js -->
            </div>
        </div>

        <!-- Side Drawer: Chat & Participants -->
        <aside class="meet-drawer open" id="meetDrawer">
            <div class="drawer-header">
                <div class="drawer-tabs">
                    <button type="button" class="drawer-tab active" data-panel="chatPanel">
                        <i class="fa-solid fa-comments"></i> Chat
                    </button>
                    <button type="button" class="drawer-tab" data-panel="participantsPanel">
                        <i class="fa-solid fa-users"></i> People (<span id="participantCount">1</span>)
                    </button>
                </div>
                <button type="button" class="drawer-close" id="closeDrawerBtn" title="Close panel">&times;</button>
            </div>

            <!-- Chat Panel -->
            <div class="drawer-panel active" id="chatPanel">
                <div class="chat-messages" id="chatMessages">
                    <div class="chat-system">Messages are saved securely to the meeting transcript.</div>
                </div>
                <div class="typing-indicator" id="typingIndicator"></div>
                <div class="chat-composer">
                    <div class="chat-recipient-row">
                        <span>To:</span>
                        <select id="chatRecipient">
                            <option value="everyone">Everyone in meeting</option>
                        </select>
                        <a href="${pageContext.request.contextPath}/transcript/${meetingCode}?download=1"
                           class="btn btn-ghost btn-sm" style="padding:3px 7px; font-size:0.72rem;" title="Download Transcript">
                            <i class="fa-solid fa-download"></i>
                        </a>
                    </div>
                    <div class="emoji-strip">
                        <button type="button" class="emoji-btn" data-emoji="👍">👍</button>
                        <button type="button" class="emoji-btn" data-emoji="👋">👋</button>
                        <button type="button" class="emoji-btn" data-emoji="😂">😂</button>
                        <button type="button" class="emoji-btn" data-emoji="❤️">❤️</button>
                        <button type="button" class="emoji-btn" data-emoji="🎉">🎉</button>
                        <button type="button" class="emoji-btn" data-emoji="🔥">🔥</button>
                        <button type="button" class="emoji-btn" data-emoji="✅">✅</button>
                    </div>
                    <form class="chat-input-row" id="chatForm">
                        <input type="text" id="chatInput" placeholder="Type a message..." autocomplete="off" maxlength="2000">
                        <button type="submit" class="btn btn-primary btn-sm" title="Send">
                            <i class="fa-solid fa-paper-plane"></i>
                        </button>
                    </form>
                </div>
            </div>

            <!-- Participants Panel -->
            <div class="drawer-panel" id="participantsPanel">
                <div class="participants-toolbar">
                    <input type="text" class="form-control" id="participantSearch"
                           placeholder="Search participants..." style="padding:8px 11px; font-size:0.84rem;">
                    <div class="host-toolbar" id="hostToolbar" style="display:none;">
                        <button type="button" class="btn btn-secondary btn-sm" id="muteAllBtn">
                            <i class="fa-solid fa-microphone-slash"></i> Mute All
                        </button>
                        <button type="button" class="btn btn-secondary btn-sm" id="toggleLockBtn">
                            <i class="fa-solid fa-lock"></i> Lock Room
                        </button>
                        <button type="button" class="btn btn-danger btn-sm" id="endMeetingAllBtn">
                            <i class="fa-solid fa-phone-slash"></i> End for All
                        </button>
                    </div>
                </div>
                <div class="participants-list" id="participantsList"></div>
            </div>
        </aside>
    </div>

    <!-- Reactions Popover -->
    <div class="reactions-popover" id="reactionsPopover">
        <button type="button" data-react="👍">👍</button>
        <button type="button" data-react="👏">👏</button>
        <button type="button" data-react="❤️">❤️</button>
        <button type="button" data-react="😂">😂</button>
        <button type="button" data-react="🎉">🎉</button>
        <button type="button" data-react="😮">😮</button>
    </div>

    <!-- Bottom Controls -->
    <footer class="meet-controls">
        <button type="button" class="ctrl-btn" id="micBtn" title="Mute/Unmute (M)">
            <i class="fa-solid fa-microphone"></i><span>Mic</span>
        </button>
        <button type="button" class="ctrl-btn" id="camBtn" title="Camera On/Off (V)">
            <i class="fa-solid fa-video"></i><span>Camera</span>
        </button>
        <button type="button" class="ctrl-btn" id="screenBtn" title="Share Screen (S)">
            <i class="fa-solid fa-display"></i><span>Share</span>
        </button>
        <button type="button" class="ctrl-btn" id="handBtn" title="Raise Hand (H)">
            <i class="fa-solid fa-hand"></i><span>Raise</span>
        </button>
        <button type="button" class="ctrl-btn" id="reactBtn" title="Reactions">
            <i class="fa-regular fa-face-smile"></i><span>React</span>
        </button>
        <button type="button" class="ctrl-btn" id="recordBtn" title="Record locally (.webm)">
            <i class="fa-solid fa-record-vinyl"></i><span>Record</span>
        </button>
        <button type="button" class="ctrl-btn" id="settingsBtn" title="Audio/Video Settings">
            <i class="fa-solid fa-gear"></i><span>Settings</span>
        </button>
        <button type="button" class="ctrl-btn active" id="chatToggleBtn" title="Chat (C)">
            <i class="fa-solid fa-comments"></i><span>Chat</span>
            <span class="ctrl-badge" id="chatBadge">0</span>
        </button>
        <button type="button" class="ctrl-btn" id="peopleToggleBtn" title="Participants (P)">
            <i class="fa-solid fa-users"></i><span>People</span>
        </button>
        <button type="button" class="ctrl-btn leave" id="leaveBtn" title="Leave Meeting">
            <i class="fa-solid fa-phone-slash"></i><span>Leave</span>
        </button>
    </footer>
</div>

<!-- Settings Modal -->
<div class="modal-backdrop" id="settingsModal">
    <div class="modal-card">
        <div class="modal-header">
            <h2>Audio &amp; Video Settings</h2>
            <button class="modal-close" onclick="closeModal('settingsModal')">&times;</button>
        </div>
        <div class="form-group">
            <label class="form-label">Camera Device</label>
            <select class="form-control" id="settingsCamSelect"></select>
        </div>
        <div class="form-group">
            <label class="form-label">Microphone Device</label>
            <select class="form-control" id="settingsMicSelect"></select>
        </div>
        <div class="form-group" style="display:flex; align-items:center; justify-content:space-between;">
            <label class="form-label" style="margin:0;">Mirror my video preview</label>
            <input type="checkbox" id="mirrorToggle" checked style="width:18px; height:18px;">
        </div>
        <p style="font-size:0.78rem; color:var(--text-muted); margin:8px 0 16px;">
            Shortcuts: <code>M</code> Mute &bull; <code>V</code> Video &bull; <code>C</code> Chat &bull; <code>P</code> People &bull; <code>H</code> Hand &bull; <code>S</code> Screen
        </p>
        <div style="display:flex; justify-content:flex-end; gap:8px;">
            <button type="button" class="btn btn-primary" onclick="closeModal('settingsModal')">Done</button>
        </div>
    </div>
</div>

<!-- Toast area inside meeting -->
<div class="flash-container" id="flashContainer" style="top:68px;"></div>

<script>
    window.MEET_ICE_SERVERS = ${iceServersJson};
</script>
<script src="${pageContext.request.contextPath}/js/app.js"></script>
<script src="${pageContext.request.contextPath}/js/webrtc-meet.js"></script>
</body>
</html>
