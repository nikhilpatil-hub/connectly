/**
 * Connectly — Complete WebRTC Mesh + Jakarta WebSocket 2.1 WebSocket Client
 * Pure Classic Java backend (no Socket.io, no Spring Boot).
 */
(function () {
    const shell = document.getElementById('meetShell');
    if (!shell) return;

    const ctx = shell.dataset.context || '';
    const roomCode = shell.dataset.room;
    const displayName = shell.dataset.name || 'Guest';
    let micEnabled = shell.dataset.mic !== undefined ? shell.dataset.mic === 'true' : true;
    let camEnabled = shell.dataset.cam !== undefined ? shell.dataset.cam === 'true' : true;
    const prefCamDevice = shell.dataset.camDevice || '';
    const prefMicDevice = shell.dataset.micDevice || '';
    const passcode = shell.dataset.passcode || '';

    const iceServers = Array.isArray(window.MEET_ICE_SERVERS) && window.MEET_ICE_SERVERS.length
        ? window.MEET_ICE_SERVERS
        : [{ urls: 'stun:stun.l.google.com:19302' }];

    // DOM refs
    const videoGrid = document.getElementById('videoGrid');
    const connStatus = document.getElementById('connStatus');
    const lockBadge = document.getElementById('lockBadge');
    const callTimerEl = document.getElementById('callTimer');
    const meetTitleEl = document.getElementById('meetTitle');
    const meetDrawer = document.getElementById('meetDrawer');
    const closeDrawerBtn = document.getElementById('closeDrawerBtn');
    const chatMessages = document.getElementById('chatMessages');
    const chatForm = document.getElementById('chatForm');
    const chatInput = document.getElementById('chatInput');
    const chatRecipient = document.getElementById('chatRecipient');
    const typingIndicator = document.getElementById('typingIndicator');
    const participantsList = document.getElementById('participantsList');
    const participantCountEl = document.getElementById('participantCount');
    const participantSearch = document.getElementById('participantSearch');
    const hostToolbar = document.getElementById('hostToolbar');
    const muteAllBtn = document.getElementById('muteAllBtn');
    const toggleLockBtn = document.getElementById('toggleLockBtn');
    const endMeetingAllBtn = document.getElementById('endMeetingAllBtn');
    const micBtn = document.getElementById('micBtn');
    const camBtn = document.getElementById('camBtn');
    const screenBtn = document.getElementById('screenBtn');
    const handBtn = document.getElementById('handBtn');
    const reactBtn = document.getElementById('reactBtn');
    const reactionsPopover = document.getElementById('reactionsPopover');
    const reactionsLayer = document.getElementById('reactionsLayer');
    const recordBtn = document.getElementById('recordBtn');
    const recIndicator = document.getElementById('recIndicator');
    const settingsBtn = document.getElementById('settingsBtn');
    const settingsCamSelect = document.getElementById('settingsCamSelect');
    const settingsMicSelect = document.getElementById('settingsMicSelect');
    const mirrorToggle = document.getElementById('mirrorToggle');
    const chatToggleBtn = document.getElementById('chatToggleBtn');
    const peopleToggleBtn = document.getElementById('peopleToggleBtn');
    const chatBadge = document.getElementById('chatBadge');
    const layoutToggleBtn = document.getElementById('layoutToggleBtn');
    const leaveBtn = document.getElementById('leaveBtn');

    // State
    let ws = null;
    let myPeerId = null;
    let myAvatarColor = '#f97316';
    let isHost = false;
    let isLocked = false;
    let handRaised = false;
    let screenSharing = false;
    let mirrored = true;
    let spotlightMode = false;
    let pinnedPeerId = null;
    let unreadCount = 0;
    let activeDrawerTab = 'chatPanel';

    let localStream = null;
    let screenStream = null;
    const peerConnections = new Map(); // peerId -> RTCPeerConnection
    const peers = new Map();           // peerId -> peer meta object
    const remoteStreams = new Map();   // peerId -> MediaStream
    const typingUsers = new Map();     // peerId -> timeout
    let typingSent = false;
    let typingDebounce = null;
    let mediaRecorder = null;
    let recordedChunks = [];
    let heartbeatTimer = null;
    let timerSeconds = 0;

    // -------------------------------------------------------------------------
    // Call Timer
    // -------------------------------------------------------------------------
    setInterval(() => {
        timerSeconds++;
        const h = Math.floor(timerSeconds / 3600);
        const m = Math.floor((timerSeconds % 3600) / 60);
        const s = timerSeconds % 60;
        callTimerEl.textContent = h > 0
            ? `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`
            : `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
    }, 1000);

    // -------------------------------------------------------------------------
    // Local Media Initialization (Graceful fallback if no camera/mic)
    // -------------------------------------------------------------------------
    async function initLocalMedia(camId, micId) {
        if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
            camEnabled = false;
            micEnabled = false;
            showToast('Camera/Mic API unavailable — joined in chat & view mode.', 'info', 4500);
            updateControlButtons();
            return;
        }
        const constraints = {
            video: camId ? { deviceId: { exact: camId } } : { width: { ideal: 1280 }, height: { ideal: 720 } },
            audio: micId ? { deviceId: { exact: micId }, echoCancellation: true, noiseSuppression: true } : { echoCancellation: true, noiseSuppression: true }
        };
        try {
            localStream = await navigator.mediaDevices.getUserMedia(constraints);
        } catch (err) {
            try {
                localStream = await navigator.mediaDevices.getUserMedia({ video: false, audio: true });
                camEnabled = false;
                showToast('No camera found — audio only mode active.', 'info');
            } catch (err2) {
                localStream = null;
                camEnabled = false;
                micEnabled = false;
                showToast('No camera/mic available — joined in listen & chat mode.', 'info', 4500);
            }
        }
        if (localStream) {
            localStream.getVideoTracks().forEach(t => (t.enabled = camEnabled));
            localStream.getAudioTracks().forEach(t => (t.enabled = micEnabled));
            setupSpeakingDetector('local', localStream);
        }
        await populateSettingsDevices();
        updateControlButtons();
    }

    async function populateSettingsDevices() {
        if (!navigator.mediaDevices || !navigator.mediaDevices.enumerateDevices) return;
        try {
            const devices = await navigator.mediaDevices.enumerateDevices();
            const cams = devices.filter(d => d.kind === 'videoinput');
            const mics = devices.filter(d => d.kind === 'audioinput');
            settingsCamSelect.innerHTML = cams.length
                ? cams.map((d, i) => `<option value="${d.deviceId}">${escapeHtml(d.label || 'Camera ' + (i + 1))}</option>`).join('')
                : '<option value="">No camera found</option>';
            settingsMicSelect.innerHTML = mics.length
                ? mics.map((d, i) => `<option value="${d.deviceId}">${escapeHtml(d.label || 'Microphone ' + (i + 1))}</option>`).join('')
                : '<option value="">No microphone found</option>';
            if (prefCamDevice) settingsCamSelect.value = prefCamDevice;
            if (prefMicDevice) settingsMicSelect.value = prefMicDevice;
        } catch (e) {}
    }

    // -------------------------------------------------------------------------
    // WebSocket Connection (Jakarta WebSocket 2.1 /ws/meet/{roomCode})
    // -------------------------------------------------------------------------
    function connectWebSocket() {
        const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
        const wsUrl = `${protocol}//${window.location.host}${ctx}/ws/meet/${encodeURIComponent(roomCode)}`;
        ws = new WebSocket(wsUrl);

        ws.addEventListener('open', () => {
            connStatus.textContent = 'Connected';
            connStatus.style.color = '#34d399';
            sendWs({
                type: 'join',
                mode: 'meet',
                displayName: displayName,
                passcode: passcode,
                audioEnabled: micEnabled,
                videoEnabled: camEnabled
            });
            heartbeatTimer = setInterval(() => {
                if (ws && ws.readyState === WebSocket.OPEN) {
                    ws.send(JSON.stringify({ type: 'ping' }));
                }
            }, 25000);
        });

        ws.addEventListener('message', async (event) => {
            let msg;
            try { msg = JSON.parse(event.data); } catch (e) { return; }

            switch (msg.type) {
                case 'welcome':
                    const wOverlay = document.getElementById('waitingOverlay');
                    if (wOverlay) wOverlay.classList.remove('open');
                    myPeerId = msg.peerId;
                    myAvatarColor = msg.avatarColor || '#f97316';
                    isHost = Boolean(msg.isHost);
                    isLocked = Boolean(msg.isLocked);
                    window._connectlyWaitingEnabled = Boolean(msg.waitingRoom);
                    if (msg.meetingTitle) meetTitleEl.textContent = msg.meetingTitle;
                    updateLockUI();
                    updateWaitingUI();
                    if (isHost) hostToolbar.style.display = 'flex';

                    peers.set(myPeerId, {
                        peerId: myPeerId,
                        displayName: msg.displayName || displayName,
                        avatarColor: myAvatarColor,
                        isHost: isHost,
                        audioEnabled: micEnabled,
                        videoEnabled: camEnabled,
                        screenSharing: screenSharing,
                        handRaised: handRaised,
                        isLocal: true
                    });

                    // Sync pending Waiting Room requests for hosts
                    if (isHost && Array.isArray(msg.pendingPeers)) {
                        window._connectlyPending.clear();
                        msg.pendingPeers.forEach(wp => window._connectlyPending.set(wp.peerId, wp));
                        renderWaitingQueue();
                    }

                    // Render persisted JDBC chat history (including file attachments)
                    if (Array.isArray(msg.chatHistory)) {
                        msg.chatHistory.forEach(item => appendChatMessage(item, true));
                    }

                    // Sync collaborative whiteboard snapshot for late joiners
                    if (window.ConnectlyWhiteboard && Array.isArray(msg.whiteboard)) {
                        window.ConnectlyWhiteboard.syncSnapshot(msg.whiteboard);
                    }

                    // Render local tile first
                    renderVideoGrid();
                    renderParticipants();

                    // Initiate WebRTC offers to all existing peers in the room
                    if (Array.isArray(msg.peers)) {
                        for (const p of msg.peers) {
                            peers.set(p.peerId, p);
                            await createPeerConnection(p.peerId, true);
                        }
                        renderVideoGrid();
                        renderParticipants();
                    }
                    break;

                case 'peer-joined':
                    if (msg.peer && msg.peer.peerId !== myPeerId) {
                        peers.set(msg.peer.peerId, msg.peer);
                        // Existing peer waits for offer from the newly joined peer
                        await createPeerConnection(msg.peer.peerId, false);
                        renderVideoGrid();
                        renderParticipants();
                    }
                    break;

                case 'signal':
                    await handleSignal(msg.from, msg.data);
                    break;

                case 'peer-left':
                    removePeer(msg.peerId);
                    break;

                case 'media-state':
                    if (msg.peer) {
                        const existing = peers.get(msg.peer.peerId) || {};
                        peers.set(msg.peer.peerId, Object.assign({}, existing, msg.peer, { isLocal: msg.peer.peerId === myPeerId }));
                        updateTileState(msg.peer.peerId);
                        renderParticipants();
                    }
                    break;

                case 'chat':
                    appendChatMessage(msg, false);
                    break;

                case 'system':
                    appendSystemMessage(msg.content);
                    break;

                case 'typing':
                    handleTypingUpdate(msg.peerId, msg.displayName, msg.isTyping);
                    break;

                case 'reaction':
                    spawnFloatingReaction(msg.emoji, msg.displayName);
                    break;

                case 'force-mute':
                    if (micEnabled) {
                        micEnabled = false;
                        if (localStream) localStream.getAudioTracks().forEach(t => (t.enabled = false));
                        updateControlButtons();
                        updateTileState(myPeerId);
                        showToast(`Host (${msg.by}) muted your microphone.`, 'info');
                    }
                    break;

                case 'kicked':
                    showToast(`You were removed from the meeting by ${msg.by}.`, 'error', 5000);
                    cleanupAndExit(true);
                    break;

                case 'room-lock':
                    isLocked = Boolean(msg.isLocked);
                    updateLockUI();
                    showToast(isLocked ? 'Meeting room locked by host.' : 'Meeting room unlocked.', 'info');
                    break;

                case 'meeting-ended':
                    showToast(`The host (${msg.by}) ended the meeting.`, 'info', 5000);
                    cleanupAndExit(true);
                    break;

                case 'waiting-pending':
                    const overlayEl = document.getElementById('waitingOverlay');
                    if (overlayEl) overlayEl.classList.add('open');
                    connStatus.textContent = 'In Waiting Room';
                    connStatus.style.color = '#facc15';
                    break;

                case 'waiting-request':
                    if (isHost && msg.peer) {
                        window._connectlyPending.set(msg.peer.peerId, msg.peer);
                        renderWaitingQueue();
                        showToast(`${msg.peer.displayName} is waiting to join!`, 'info', 5000);
                    }
                    break;

                case 'waiting-removed':
                    window._connectlyPending.delete(msg.peerId);
                    renderWaitingQueue();
                    break;

                case 'waiting-rejected':
                    showToast(`The host (${msg.by}) declined your request to join.`, 'error', 5000);
                    setTimeout(() => { window.location.href = `${ctx}/lobby/${roomCode}`; }, 1800);
                    break;

                case 'waiting-room-state':
                    window._connectlyWaitingEnabled = Boolean(msg.waitingRoom);
                    updateWaitingUI();
                    showToast(window._connectlyWaitingEnabled ? 'Waiting Room enabled.' : 'Waiting Room disabled.', 'info');
                    break;

                case 'wb-stroke':
                    if (window.ConnectlyWhiteboard) {
                        window.ConnectlyWhiteboard.addRemoteStroke(msg.stroke);
                    }
                    break;

                case 'wb-sync':
                    if (window.ConnectlyWhiteboard) {
                        window.ConnectlyWhiteboard.syncSnapshot(msg.whiteboard);
                    }
                    break;

                case 'wb-clear':
                    if (window.ConnectlyWhiteboard) {
                        window.ConnectlyWhiteboard.clearLocal();
                    }
                    showToast(`${msg.by || 'Someone'} cleared the whiteboard.`, 'info');
                    break;

                case 'error':
                    showToast(msg.message || 'Unable to join room.', 'error', 6000);
                    connStatus.textContent = 'Blocked';
                    connStatus.style.color = '#f87171';
                    setTimeout(() => { window.location.href = `${ctx}/lobby/${roomCode}`; }, 2200);
                    break;

                default:
                    break;
            }
        });

        ws.addEventListener('close', () => {
            if (heartbeatTimer) clearInterval(heartbeatTimer);
            connStatus.textContent = 'Disconnected';
            connStatus.style.color = '#f87171';
        });

        ws.addEventListener('error', () => {
            connStatus.textContent = 'Connection error';
            connStatus.style.color = '#f87171';
        });
    }

    function sendWs(payload) {
        if (ws && ws.readyState === WebSocket.OPEN) {
            ws.send(JSON.stringify(payload));
        }
    }

    // -------------------------------------------------------------------------
    // WebRTC Peer Connection Management (Modern addTrack / ontrack / replaceTrack)
    // -------------------------------------------------------------------------
    async function createPeerConnection(peerId, shouldOffer) {
        if (peerConnections.has(peerId)) {
            return peerConnections.get(peerId);
        }

        const pc = new RTCPeerConnection({ iceServers });
        pc._pendingCandidates = [];
        peerConnections.set(peerId, pc);

        // Attach current active local tracks (screen share takes priority over webcam)
        const activeVideoTrack = (screenSharing && screenStream)
            ? screenStream.getVideoTracks()[0]
            : (localStream ? localStream.getVideoTracks()[0] : null);
        const activeAudioTrack = localStream ? localStream.getAudioTracks()[0] : null;

        if (activeAudioTrack) {
            pc.addTrack(activeAudioTrack, localStream);
        }
        if (activeVideoTrack) {
            pc.addTrack(activeVideoTrack, screenSharing && screenStream ? screenStream : localStream);
        }

        // If user has no local media at all, add recvonly transceivers so remote video/audio flows in!
        if (!activeAudioTrack) {
            try { pc.addTransceiver('audio', { direction: 'recvonly' }); } catch (e) {}
        }
        if (!activeVideoTrack) {
            try { pc.addTransceiver('video', { direction: 'recvonly' }); } catch (e) {}
        }

        pc.onicecandidate = (event) => {
            if (event.candidate) {
                sendWs({ type: 'signal', to: peerId, data: { ice: event.candidate } });
            }
        };

        pc.ontrack = (event) => {
            let stream = remoteStreams.get(peerId);
            if (!stream) {
                stream = (event.streams && event.streams[0]) ? event.streams[0] : new MediaStream();
                remoteStreams.set(peerId, stream);
            }
            if (!stream.getTracks().some(t => t.id === event.track.id)) {
                stream.addTrack(event.track);
            }
            attachStreamToTile(peerId, stream);
            setupSpeakingDetector(peerId, stream);
        };

        pc.onconnectionstatechange = () => {
            if (pc.connectionState === 'failed') {
                console.warn('WebRTC connection failed with', peerId);
            }
        };

        if (shouldOffer) {
            try {
                const offer = await pc.createOffer();
                await pc.setLocalDescription(offer);
                sendWs({ type: 'signal', to: peerId, data: { sdp: pc.localDescription } });
            } catch (err) {
                console.error('Failed to create offer:', err);
            }
        }
        return pc;
    }

    async function handleSignal(fromPeerId, data) {
        if (!fromPeerId || !data) return;
        let pc = peerConnections.get(fromPeerId);
        if (!pc) {
            pc = await createPeerConnection(fromPeerId, false);
        }

        try {
            if (data.sdp) {
                const desc = new RTCSessionDescription(data.sdp);
                // Ignore glare collisions smoothly
                if (desc.type === 'offer' && pc.signalingState !== 'stable') {
                    await Promise.all([
                        pc.setLocalDescription({ type: 'rollback' }).catch(() => {}),
                        pc.setRemoteDescription(desc)
                    ]);
                } else {
                    await pc.setRemoteDescription(desc);
                }

                // Flush queued ICE candidates
                while (pc._pendingCandidates && pc._pendingCandidates.length) {
                    const cand = pc._pendingCandidates.shift();
                    await pc.addIceCandidate(new RTCIceCandidate(cand)).catch(() => {});
                }

                if (desc.type === 'offer') {
                    const answer = await pc.createAnswer();
                    await pc.setLocalDescription(answer);
                    sendWs({ type: 'signal', to: fromPeerId, data: { sdp: pc.localDescription } });
                }
            } else if (data.ice) {
                if (pc.remoteDescription && pc.remoteDescription.type) {
                    await pc.addIceCandidate(new RTCIceCandidate(data.ice)).catch(() => {});
                } else {
                    pc._pendingCandidates.push(data.ice);
                }
            }
        } catch (err) {
            console.error('Signal error from', fromPeerId, err);
        }
    }

    function removePeer(peerId) {
        const pc = peerConnections.get(peerId);
        if (pc) {
            try { pc.close(); } catch (e) {}
            peerConnections.delete(peerId);
        }
        remoteStreams.delete(peerId);
        peers.delete(peerId);
        if (pinnedPeerId === peerId) pinnedPeerId = null;
        renderVideoGrid();
        renderParticipants();
    }

    function replaceTrackOnAllPeers(kind, newTrack) {
        peerConnections.forEach(async (pc, peerId) => {
            const sender = pc.getSenders().find(s => s.track && s.track.kind === kind);
            if (sender) {
                try {
                    await sender.replaceTrack(newTrack);
                } catch (err) {
                    console.warn('replaceTrack failed:', err);
                }
            } else if (newTrack) {
                try {
                    pc.addTrack(newTrack, screenSharing && screenStream ? screenStream : localStream);
                    const offer = await pc.createOffer();
                    await pc.setLocalDescription(offer);
                    sendWs({ type: 'signal', to: peerId, data: { sdp: pc.localDescription } });
                } catch (e) {}
            }
        });
    }

    // -------------------------------------------------------------------------
    // Video Tiles & Dynamic Grid Layout
    // -------------------------------------------------------------------------
    function renderVideoGrid() {
        const list = Array.from(peers.values());
        const count = list.length;

        videoGrid.className = 'video-grid';
        if (spotlightMode && count > 1) {
            videoGrid.classList.add('spotlight-mode');
        } else if (count <= 1) {
            videoGrid.classList.add('count-1');
        } else if (count === 2) {
            videoGrid.classList.add('count-2');
        } else if (count <= 4) {
            videoGrid.classList.add('count-4');
        } else {
            videoGrid.classList.add('count-many');
        }

        // Preserve existing video elements by ID to avoid blinking
        if (spotlightMode && count > 1) {
            const mainPeer = list.find(p => p.peerId === pinnedPeerId) || list.find(p => p.screenSharing) || list[list.length - 1];
            const others = list.filter(p => p.peerId !== mainPeer.peerId);
            videoGrid.innerHTML = '';
            videoGrid.appendChild(buildOrGetTile(mainPeer));
            const strip = document.createElement('div');
            strip.className = 'tile-strip';
            others.forEach(p => strip.appendChild(buildOrGetTile(p)));
            videoGrid.appendChild(strip);
        } else {
            const existingIds = new Set(list.map(p => p.peerId));
            Array.from(videoGrid.querySelectorAll('.video-tile')).forEach(el => {
                if (!existingIds.has(el.dataset.peerId)) el.remove();
            });
            const strip = videoGrid.querySelector('.tile-strip');
            if (strip) strip.remove();
            list.forEach(p => {
                const tile = buildOrGetTile(p);
                if (!tile.parentElement || tile.parentElement !== videoGrid) {
                    videoGrid.appendChild(tile);
                }
            });
        }
    }

    const tileCache = new Map();

    function buildOrGetTile(peer) {
        let tile = tileCache.get(peer.peerId);
        if (!tile) {
            tile = document.createElement('div');
            tile.className = 'video-tile';
            tile.id = `tile-${peer.peerId}`;
            tile.dataset.peerId = peer.peerId;
            tile.innerHTML = `
                <video autoplay playsinline ${peer.isLocal ? 'muted' : ''}></video>
                <div class="tile-avatar-fallback">
                    <div class="tile-avatar-circle"></div>
                    <div class="tile-fallback-name" style="font-weight:600; color:#e2e8f0;"></div>
                </div>
                <div class="tile-overlay-top">
                    <div class="tile-badges"></div>
                    <button type="button" class="tile-pin-btn" title="Spotlight / Pin">
                        <i class="fa-solid fa-thumbtack"></i>
                    </button>
                </div>
                <div class="tile-label"></div>
            `;
            tile.querySelector('.tile-pin-btn').addEventListener('click', () => {
                if (pinnedPeerId === peer.peerId && spotlightMode) {
                    spotlightMode = false;
                    pinnedPeerId = null;
                } else {
                    pinnedPeerId = peer.peerId;
                    spotlightMode = true;
                }
                layoutToggleBtn.querySelector('span').textContent = spotlightMode ? 'Spotlight' : 'Grid';
                renderVideoGrid();
            });
            tileCache.set(peer.peerId, tile);
        }

        const stream = peer.isLocal
            ? (screenSharing && screenStream ? screenStream : localStream)
            : remoteStreams.get(peer.peerId);
        if (stream) attachStreamToTile(peer.peerId, stream);
        updateTileState(peer.peerId);
        return tile;
    }

    function attachStreamToTile(peerId, stream) {
        const tile = tileCache.get(peerId);
        if (!tile) return;
        const vid = tile.querySelector('video');
        if (vid && vid.srcObject !== stream) {
            vid.srcObject = stream;
            vid.play().catch(() => {});
        }
        updateTileState(peerId);
    }

    function updateTileState(peerId) {
        const peer = peers.get(peerId);
        const tile = tileCache.get(peerId);
        if (!peer || !tile) return;

        tile.classList.toggle('mirrored', Boolean(peer.isLocal && mirrored && !peer.screenSharing));
        tile.classList.toggle('screen-tile', Boolean(peer.screenSharing));
        tile.classList.toggle('pinned', pinnedPeerId === peerId && spotlightMode);

        const vid = tile.querySelector('video');
        const hasTrack = vid && vid.srcObject && vid.srcObject.getVideoTracks().some(t => t.readyState === 'live');
        const showVideo = (peer.videoEnabled || peer.screenSharing) && hasTrack;

        const fallback = tile.querySelector('.tile-avatar-fallback');
        const circle = tile.querySelector('.tile-avatar-circle');
        const fbName = tile.querySelector('.tile-fallback-name');
        circle.style.background = peer.avatarColor || '#f97316';
        circle.textContent = initialsOf(peer.displayName);
        fbName.textContent = peer.displayName + (peer.isLocal ? ' (You)' : '');
        fallback.classList.toggle('hidden', Boolean(showVideo));

        const badges = tile.querySelector('.tile-badges');
        badges.innerHTML = '';
        if (peer.handRaised) {
            badges.innerHTML += '<span class="tile-badge hand"><i class="fa-solid fa-hand"></i> Raised Hand</span>';
        }
        if (peer.screenSharing) {
            badges.innerHTML += '<span class="tile-badge screen"><i class="fa-solid fa-display"></i> Presenting</span>';
        }

        const label = tile.querySelector('.tile-label');
        label.innerHTML = '';
        if (!peer.audioEnabled) {
            label.innerHTML += '<i class="fa-solid fa-microphone-slash muted-icon"></i>';
        }
        const nameSpan = document.createElement('span');
        nameSpan.textContent = peer.displayName + (peer.isLocal ? ' (You)' : '');
        label.appendChild(nameSpan);
        if (peer.isHost) {
            label.innerHTML += '<span class="host-tag">Host</span>';
        }
    }

    // -------------------------------------------------------------------------
    // Active Speaker Detection (Web Audio API)
    // -------------------------------------------------------------------------
    function setupSpeakingDetector(key, stream) {
        if (!stream || !stream.getAudioTracks().length) return;
        const AudioCtx = window.AudioContext || window.webkitAudioContext;
        if (!AudioCtx) return;
        try {
            const audioCtx = new AudioCtx();
            const source = audioCtx.createMediaStreamSource(stream);
            const analyser = audioCtx.createAnalyser();
            analyser.fftSize = 256;
            source.connect(analyser);
            const data = new Uint8Array(analyser.frequencyBinCount);
            const interval = setInterval(() => {
                const pid = key === 'local' ? myPeerId : key;
                const tile = pid ? tileCache.get(pid) : null;
                if (!tile || !document.body.contains(tile)) {
                    clearInterval(interval);
                    audioCtx.close().catch(() => {});
                    return;
                }
                const peer = peers.get(pid);
                if (peer && !peer.audioEnabled) {
                    tile.classList.remove('speaking');
                    return;
                }
                analyser.getByteFrequencyData(data);
                let sum = 0;
                for (let i = 0; i < data.length; i++) sum += data[i];
                const avg = sum / data.length;
                tile.classList.toggle('speaking', avg > 24);
            }, 220);
        } catch (e) {}
    }

    // -------------------------------------------------------------------------
    // Controls (Mic, Cam, Screen Share, Hand, Reactions, Record, Leave)
    // -------------------------------------------------------------------------
    function updateControlButtons() {
        micBtn.classList.toggle('off', !micEnabled);
        micBtn.innerHTML = micEnabled
            ? '<i class="fa-solid fa-microphone"></i><span>Mic</span>'
            : '<i class="fa-solid fa-microphone-slash"></i><span>Unmute</span>';

        camBtn.classList.toggle('off', !camEnabled);
        camBtn.innerHTML = camEnabled
            ? '<i class="fa-solid fa-video"></i><span>Camera</span>'
            : '<i class="fa-solid fa-video-slash"></i><span>Start Cam</span>';

        screenBtn.classList.toggle('active', screenSharing);
        screenBtn.innerHTML = screenSharing
            ? '<i class="fa-solid fa-stop"></i><span>Stop Share</span>'
            : '<i class="fa-solid fa-display"></i><span>Share</span>';

        handBtn.classList.toggle('active', handRaised);
    }

    function syncMyState() {
        const me = peers.get(myPeerId);
        if (me) {
            me.audioEnabled = micEnabled;
            me.videoEnabled = camEnabled;
            me.screenSharing = screenSharing;
            me.handRaised = handRaised;
            updateTileState(myPeerId);
            renderParticipants();
        }
        sendWs({
            type: 'media-state',
            audioEnabled: micEnabled,
            videoEnabled: camEnabled,
            screenSharing: screenSharing,
            handRaised: handRaised
        });
    }

    function toggleMic() {
        if (!localStream || !localStream.getAudioTracks().length) {
            showToast('No microphone available.', 'error');
            return;
        }
        micEnabled = !micEnabled;
        localStream.getAudioTracks().forEach(t => (t.enabled = micEnabled));
        updateControlButtons();
        syncMyState();
    }

    function toggleCam() {
        if (!localStream || !localStream.getVideoTracks().length) {
            showToast('No camera available.', 'error');
            return;
        }
        camEnabled = !camEnabled;
        localStream.getVideoTracks().forEach(t => (t.enabled = camEnabled));
        updateControlButtons();
        syncMyState();
    }

    async function toggleScreenShare() {
        if (screenSharing) {
            stopScreenShare();
            return;
        }
        if (!navigator.mediaDevices || !navigator.mediaDevices.getDisplayMedia) {
            showToast('Screen sharing is not supported in this browser.', 'error');
            return;
        }
        try {
            screenStream = await navigator.mediaDevices.getDisplayMedia({ video: true, audio: false });
            screenSharing = true;
            const screenTrack = screenStream.getVideoTracks()[0];
            replaceTrackOnAllPeers('video', screenTrack);
            attachStreamToTile(myPeerId, screenStream);
            screenTrack.onended = () => stopScreenShare();
            updateControlButtons();
            syncMyState();
            showToast('You are now sharing your screen.', 'success');
        } catch (err) {
            screenSharing = false;
        }
    }

    function stopScreenShare() {
        if (!screenSharing) return;
        screenSharing = false;
        if (screenStream) {
            screenStream.getTracks().forEach(t => t.stop());
            screenStream = null;
        }
        const camTrack = localStream ? localStream.getVideoTracks()[0] : null;
        replaceTrackOnAllPeers('video', camTrack || null);
        if (localStream) attachStreamToTile(myPeerId, localStream);
        updateControlButtons();
        syncMyState();
    }

    function toggleHand() {
        handRaised = !handRaised;
        updateControlButtons();
        syncMyState();
    }

    function toggleRecording() {
        if (mediaRecorder && mediaRecorder.state === 'recording') {
            mediaRecorder.stop();
            return;
        }
        const source = screenSharing && screenStream ? screenStream : localStream;
        if (!source) {
            showToast('No media stream available to record.', 'error');
            return;
        }
        try {
            recordedChunks = [];
            mediaRecorder = new MediaRecorder(source);
            mediaRecorder.ondataavailable = (e) => {
                if (e.data && e.data.size > 0) recordedChunks.push(e.data);
            };
            mediaRecorder.onstop = () => {
                const blob = new Blob(recordedChunks, { type: 'video/webm' });
                const url = URL.createObjectURL(blob);
                const a = document.createElement('a');
                a.href = url;
                a.download = `meeting-${roomCode}-${Date.now()}.webm`;
                a.click();
                setTimeout(() => URL.revokeObjectURL(url), 5000);
                recIndicator.classList.remove('active');
                recordBtn.classList.remove('active');
                showToast('Recording saved to your downloads!', 'success');
            };
            mediaRecorder.start();
            recIndicator.classList.add('active');
            recordBtn.classList.add('active');
            showToast('Recording started (local .webm).', 'info');
        } catch (err) {
            showToast('Recording not supported: ' + err.message, 'error');
        }
    }

    function spawnFloatingReaction(emoji, name) {
        const el = document.createElement('div');
        el.className = 'floating-reaction';
        el.style.left = (15 + Math.random() * 70) + '%';
        const em = document.createElement('div');
        em.textContent = emoji;
        const lbl = document.createElement('span');
        lbl.textContent = name || '';
        el.appendChild(em);
        el.appendChild(lbl);
        reactionsLayer.appendChild(el);
        setTimeout(() => el.remove(), 2900);
    }

    window._connectlyPending = new Map();
    window._connectlyWaitingEnabled = false;

    function updateLockUI() {
        lockBadge.style.display = isLocked ? 'inline-flex' : 'none';
        if (toggleLockBtn) {
            toggleLockBtn.innerHTML = isLocked
                ? '<i class="fa-solid fa-lock-open"></i> Unlock'
                : '<i class="fa-solid fa-lock"></i> Lock';
        }
    }

    function updateWaitingUI() {
        const wBadge = document.getElementById('waitingBadge');
        const wBtn = document.getElementById('toggleWaitingBtn');
        if (wBadge) wBadge.style.display = window._connectlyWaitingEnabled ? 'inline-flex' : 'none';
        if (wBtn) {
            wBtn.classList.toggle('btn-primary', window._connectlyWaitingEnabled);
            wBtn.classList.toggle('btn-secondary', !window._connectlyWaitingEnabled);
            wBtn.innerHTML = window._connectlyWaitingEnabled
                ? '<i class="fa-solid fa-door-closed"></i> Waiting ON'
                : '<i class="fa-solid fa-door-open"></i> Waiting';
        }
    }

    function renderWaitingQueue() {
        const box = document.getElementById('waitingQueueBox');
        const listEl = document.getElementById('waitingQueueList');
        const countEl = document.getElementById('waitingCount');
        const pplBadge = document.getElementById('waitingPeopleBadge');
        if (!box || !listEl) return;

        const items = Array.from(window._connectlyPending.values());
        if (countEl) countEl.textContent = String(items.length);
        if (pplBadge) {
            pplBadge.textContent = String(items.length);
            pplBadge.classList.toggle('show', items.length > 0);
        }
        box.classList.toggle('has-items', items.length > 0);
        listEl.innerHTML = '';

        items.forEach(wp => {
            const row = document.createElement('div');
            row.className = 'waiting-queue-item';
            const nm = document.createElement('span');
            nm.textContent = wp.displayName;
            nm.style.fontWeight = '600';

            const actions = document.createElement('div');
            actions.style.display = 'flex';
            actions.style.gap = '4px';

            const admit = document.createElement('button');
            admit.type = 'button';
            admit.className = 'btn btn-primary btn-sm';
            admit.style.padding = '3px 7px';
            admit.style.fontSize = '0.7rem';
            admit.textContent = 'Admit';
            admit.onclick = () => sendWs({ type: 'host-action', action: 'admit-peer', targetPeerId: wp.peerId });

            const reject = document.createElement('button');
            reject.type = 'button';
            reject.className = 'btn btn-danger btn-sm';
            reject.style.padding = '3px 7px';
            reject.style.fontSize = '0.7rem';
            reject.textContent = 'Deny';
            reject.onclick = () => sendWs({ type: 'host-action', action: 'reject-peer', targetPeerId: wp.peerId });

            actions.appendChild(admit);
            actions.appendChild(reject);
            row.appendChild(nm);
            row.appendChild(actions);
            listEl.appendChild(row);
        });
    }

    function cleanupAndExit(skipConfirm) {
        if (!skipConfirm && !confirm('Leave this meeting?')) return;
        if (mediaRecorder && mediaRecorder.state === 'recording') mediaRecorder.stop();
        if (screenStream) screenStream.getTracks().forEach(t => t.stop());
        if (localStream) localStream.getTracks().forEach(t => t.stop());
        peerConnections.forEach(pc => { try { pc.close(); } catch (e) {} });
        if (ws) { try { ws.close(); } catch (e) {} }
        const dest = shell.dataset.loggedIn === 'true' ? `${ctx}/home` : `${ctx}/`;
        window.location.href = dest;
    }

    // -------------------------------------------------------------------------
    // Chat (Group + Private DM + Attachments + Typing Indicator + Unread Badge)
    // -------------------------------------------------------------------------
    function appendChatMessage(msg, isHistory) {
        const isMine = (msg.senderPeerId && msg.senderPeerId === myPeerId)
            || (isHistory && msg.senderName === displayName);
        const div = document.createElement('div');
        div.className = 'chat-msg' + (isMine ? ' mine' : '') + (msg.isPrivate ? ' private' : '');

        const head = document.createElement('div');
        head.className = 'chat-msg-head';
        const author = document.createElement('strong');
        author.textContent = isMine ? 'You' : (msg.senderName || 'Guest');
        head.appendChild(author);

        if (msg.isPrivate) {
            const dm = document.createElement('span');
            dm.className = 'chat-dm-badge';
            dm.textContent = isMine ? `DM to ${msg.recipientName}` : 'Direct Message';
            head.appendChild(dm);
        }

        const time = document.createElement('span');
        time.textContent = msg.time || '';
        head.appendChild(time);

        const bubble = document.createElement('div');
        bubble.className = 'chat-bubble';
        bubble.textContent = msg.content || '';

        if (msg.attachmentStoredName) {
            const url = `${ctx}/api/attachment/${encodeURIComponent(msg.attachmentStoredName)}`;
            if (msg.isImage) {
                const a = document.createElement('a');
                a.href = url;
                a.target = '_blank';
                a.rel = 'noopener';
                const img = document.createElement('img');
                img.src = url;
                img.alt = msg.attachmentName || 'Image';
                img.className = 'chat-att-img';
                a.appendChild(img);
                bubble.appendChild(a);
            } else {
                const a = document.createElement('a');
                a.href = url;
                a.target = '_blank';
                a.rel = 'noopener';
                a.className = 'chat-att-file';
                a.innerHTML = '<i class="fa-solid fa-paperclip"></i> ';
                const fn = document.createElement('span');
                fn.textContent = `${msg.attachmentName || 'File'} (${msg.attachmentSize || ''})`;
                a.appendChild(fn);
                bubble.appendChild(a);
            }
        }

        div.appendChild(head);
        div.appendChild(bubble);
        chatMessages.appendChild(div);
        chatMessages.scrollTop = chatMessages.scrollHeight;

        const chatOpen = meetDrawer.classList.contains('open') && activeDrawerTab === 'chatPanel';
        if (!isHistory && !isMine && !chatOpen) {
            unreadCount++;
            chatBadge.textContent = unreadCount > 99 ? '99+' : String(unreadCount);
            chatBadge.classList.add('show');
        }
    }

    function appendSystemMessage(text) {
        const div = document.createElement('div');
        div.className = 'chat-system';
        div.textContent = text;
        chatMessages.appendChild(div);
        chatMessages.scrollTop = chatMessages.scrollHeight;
    }

    function handleTypingUpdate(peerId, name, isTyping) {
        if (isTyping) {
            clearTimeout(typingUsers.get(peerId)?.timer);
            typingUsers.set(peerId, { name, timer: setTimeout(() => { typingUsers.delete(peerId); renderTyping(); }, 3000) });
        } else {
            clearTimeout(typingUsers.get(peerId)?.timer);
            typingUsers.delete(peerId);
        }
        renderTyping();
    }

    function renderTyping() {
        const names = Array.from(typingUsers.values()).map(v => v.name);
        if (!names.length) {
            typingIndicator.textContent = '';
        } else if (names.length === 1) {
            typingIndicator.textContent = `${names[0]} is typing...`;
        } else {
            typingIndicator.textContent = `${names.length} people are typing...`;
        }
    }

    chatForm.addEventListener('submit', (e) => {
        e.preventDefault();
        const text = chatInput.value.trim();
        if (!text) return;
        sendWs({
            type: 'chat',
            content: text,
            recipientPeerId: chatRecipient.value || 'everyone'
        });
        chatInput.value = '';
        if (typingSent) {
            typingSent = false;
            sendWs({ type: 'typing', isTyping: false });
        }
    });

    chatInput.addEventListener('input', () => {
        if (!typingSent && chatInput.value.trim()) {
            typingSent = true;
            sendWs({ type: 'typing', isTyping: true });
        }
        clearTimeout(typingDebounce);
        typingDebounce = setTimeout(() => {
            if (typingSent) {
                typingSent = false;
                sendWs({ type: 'typing', isTyping: false });
            }
        }, 1600);
    });

    document.querySelectorAll('.emoji-btn').forEach(btn => {
        btn.addEventListener('click', () => {
            chatInput.value += btn.dataset.emoji;
            chatInput.focus();
        });
    });

    // -------------------------------------------------------------------------
    // Participants Panel & DM Recipient Dropdown
    // -------------------------------------------------------------------------
    function renderParticipants() {
        const filter = (participantSearch.value || '').trim().toLowerCase();
        const all = Array.from(peers.values());
        participantCountEl.textContent = String(all.length);

        const prevRecipient = chatRecipient.value;
        chatRecipient.innerHTML = '<option value="everyone">Everyone in meeting</option>';
        all.forEach(p => {
            if (!p.isLocal) {
                const opt = document.createElement('option');
                opt.value = p.peerId;
                opt.textContent = p.displayName + ' (Private DM)';
                chatRecipient.appendChild(opt);
            }
        });
        if (Array.from(chatRecipient.options).some(o => o.value === prevRecipient)) {
            chatRecipient.value = prevRecipient;
        }

        participantsList.innerHTML = '';
        all.filter(p => !filter || p.displayName.toLowerCase().includes(filter)).forEach(p => {
            const row = document.createElement('div');
            row.className = 'participant-row';

            const info = document.createElement('div');
            info.className = 'participant-info';
            const av = document.createElement('div');
            av.className = 'nav-avatar';
            av.style.background = p.avatarColor || '#f97316';
            av.textContent = initialsOf(p.displayName);

            const nmWrap = document.createElement('div');
            nmWrap.style.minWidth = '0';
            const nm = document.createElement('div');
            nm.className = 'participant-name';
            nm.textContent = p.displayName + (p.isLocal ? ' (You)' : '');
            nmWrap.appendChild(nm);
            if (p.isHost) {
                const tag = document.createElement('div');
                tag.style.fontSize = '0.7rem';
                tag.style.color = '#fdba74';
                tag.textContent = 'Host';
                nmWrap.appendChild(tag);
            }
            info.appendChild(av);
            info.appendChild(nmWrap);

            const icons = document.createElement('div');
            icons.className = 'participant-icons';
            if (p.handRaised) icons.innerHTML += '<i class="fa-solid fa-hand hand" title="Hand raised"></i>';
            icons.innerHTML += p.audioEnabled
                ? '<i class="fa-solid fa-microphone"></i>'
                : '<i class="fa-solid fa-microphone-slash muted"></i>';
            icons.innerHTML += p.videoEnabled
                ? '<i class="fa-solid fa-video"></i>'
                : '<i class="fa-solid fa-video-slash muted"></i>';

            if (isHost && !p.isLocal) {
                const muteB = document.createElement('button');
                muteB.className = 'host-mini-btn';
                muteB.title = 'Mute participant';
                muteB.innerHTML = '<i class="fa-solid fa-microphone-slash"></i>';
                muteB.onclick = () => sendWs({ type: 'host-action', action: 'mute-peer', targetPeerId: p.peerId });

                const kickB = document.createElement('button');
                kickB.className = 'host-mini-btn';
                kickB.title = 'Remove participant';
                kickB.innerHTML = '<i class="fa-solid fa-user-xmark"></i>';
                kickB.onclick = () => {
                    if (confirm(`Remove ${p.displayName} from meeting?`)) {
                        sendWs({ type: 'host-action', action: 'kick-peer', targetPeerId: p.peerId });
                    }
                };
                icons.appendChild(muteB);
                icons.appendChild(kickB);
            }

            row.appendChild(info);
            row.appendChild(icons);
            participantsList.appendChild(row);
        });
    }

    participantSearch.addEventListener('input', renderParticipants);

    // -------------------------------------------------------------------------
    // Drawer Tabs & Buttons
    // -------------------------------------------------------------------------
    function openDrawerTab(panelId) {
        activeDrawerTab = panelId;
        meetDrawer.classList.add('open');
        document.querySelectorAll('.drawer-tab').forEach(t => t.classList.toggle('active', t.dataset.panel === panelId));
        document.querySelectorAll('.drawer-panel').forEach(p => p.classList.toggle('active', p.id === panelId));
        chatToggleBtn.classList.toggle('active', panelId === 'chatPanel');
        peopleToggleBtn.classList.toggle('active', panelId === 'participantsPanel');
        if (panelId === 'chatPanel') {
            unreadCount = 0;
            chatBadge.classList.remove('show');
            chatMessages.scrollTop = chatMessages.scrollHeight;
        }
    }

    function closeDrawer() {
        meetDrawer.classList.remove('open');
        chatToggleBtn.classList.remove('active');
        peopleToggleBtn.classList.remove('active');
    }

    document.querySelectorAll('.drawer-tab').forEach(btn => {
        btn.addEventListener('click', () => openDrawerTab(btn.dataset.panel));
    });
    closeDrawerBtn.addEventListener('click', closeDrawer);
    chatToggleBtn.addEventListener('click', () => {
        if (meetDrawer.classList.contains('open') && activeDrawerTab === 'chatPanel') closeDrawer();
        else openDrawerTab('chatPanel');
    });
    peopleToggleBtn.addEventListener('click', () => {
        if (meetDrawer.classList.contains('open') && activeDrawerTab === 'participantsPanel') closeDrawer();
        else openDrawerTab('participantsPanel');
    });

    micBtn.addEventListener('click', toggleMic);
    camBtn.addEventListener('click', toggleCam);
    screenBtn.addEventListener('click', toggleScreenShare);
    handBtn.addEventListener('click', toggleHand);
    recordBtn.addEventListener('click', toggleRecording);
    leaveBtn.addEventListener('click', () => cleanupAndExit(false));

    reactBtn.addEventListener('click', (e) => {
        e.stopPropagation();
        reactionsPopover.classList.toggle('open');
    });
    document.addEventListener('click', () => reactionsPopover.classList.remove('open'));
    reactionsPopover.querySelectorAll('button').forEach(btn => {
        btn.addEventListener('click', (e) => {
            e.stopPropagation();
            sendWs({ type: 'reaction', emoji: btn.dataset.react });
            reactionsPopover.classList.remove('open');
        });
    });

    layoutToggleBtn.addEventListener('click', () => {
        spotlightMode = !spotlightMode;
        layoutToggleBtn.querySelector('span').textContent = spotlightMode ? 'Spotlight' : 'Grid';
        renderVideoGrid();
    });

    settingsBtn.addEventListener('click', () => openModal('settingsModal'));
    mirrorToggle.addEventListener('change', () => {
        mirrored = mirrorToggle.checked;
        if (myPeerId) updateTileState(myPeerId);
    });

    async function switchDevice(kind, deviceId) {
        if (!deviceId || !navigator.mediaDevices) return;
        try {
            const constraint = kind === 'video'
                ? { video: { deviceId: { exact: deviceId } }, audio: false }
                : { audio: { deviceId: { exact: deviceId } }, video: false };
            const newStream = await navigator.mediaDevices.getUserMedia(constraint);
            const newTrack = newStream.getTracks()[0];
            if (localStream) {
                localStream.getTracks().filter(t => t.kind === kind).forEach(old => {
                    old.stop();
                    localStream.removeTrack(old);
                });
                localStream.addTrack(newTrack);
            } else {
                localStream = newStream;
            }
            newTrack.enabled = kind === 'video' ? camEnabled : micEnabled;
            if (!screenSharing || kind === 'audio') {
                replaceTrackOnAllPeers(kind, newTrack);
                if (myPeerId) attachStreamToTile(myPeerId, localStream);
            }
            showToast(`${kind === 'video' ? 'Camera' : 'Microphone'} switched.`, 'success');
        } catch (err) {
            showToast('Could not switch device: ' + err.message, 'error');
        }
    }
    settingsCamSelect.addEventListener('change', () => switchDevice('video', settingsCamSelect.value));
    settingsMicSelect.addEventListener('change', () => switchDevice('audio', settingsMicSelect.value));

    if (muteAllBtn) muteAllBtn.addEventListener('click', () => sendWs({ type: 'host-action', action: 'mute-all' }));
    if (toggleLockBtn) toggleLockBtn.addEventListener('click', () => sendWs({ type: 'host-action', action: 'toggle-lock' }));
    const toggleWaitingBtn = document.getElementById('toggleWaitingBtn');
    if (toggleWaitingBtn) toggleWaitingBtn.addEventListener('click', () => sendWs({ type: 'host-action', action: 'toggle-waiting-room' }));
    const admitAllBtn = document.getElementById('admitAllBtn');
    if (admitAllBtn) admitAllBtn.addEventListener('click', () => sendWs({ type: 'host-action', action: 'admit-all' }));
    if (endMeetingAllBtn) endMeetingAllBtn.addEventListener('click', () => {
        if (confirm('End this meeting for all participants?')) {
            sendWs({ type: 'host-action', action: 'end-meeting' });
        }
    });

    const whiteboardBtn = document.getElementById('whiteboardBtn');
    if (whiteboardBtn && window.ConnectlyWhiteboard) {
        whiteboardBtn.addEventListener('click', () => window.ConnectlyWhiteboard.toggle());
    }

    // Secure multipart file upload inside meeting chat
    const chatAttachBtn = document.getElementById('chatAttachBtn');
    const chatFileInput = document.getElementById('chatFileInput');
    if (chatAttachBtn && chatFileInput) {
        chatAttachBtn.addEventListener('click', () => chatFileInput.click());
        chatFileInput.addEventListener('change', async () => {
            const file = chatFileInput.files && chatFileInput.files[0];
            if (!file) return;
            const recipientPeerId = chatRecipient.value || 'everyone';
            const recipientPeer = recipientPeerId !== 'everyone' ? peers.get(recipientPeerId) : null;
            const fd = new FormData();
            fd.append('roomCode', roomCode);
            fd.append('senderName', displayName);
            fd.append('recipientName', recipientPeer ? recipientPeer.displayName : 'everyone');
            fd.append('caption', chatInput.value.trim() || `Shared a file: ${file.name}`);
            fd.append('file', file);
            chatAttachBtn.disabled = true;
            try {
                const res = await fetch(`${ctx}/api/upload-attachment`, { method: 'POST', body: fd });
                const data = await res.json();
                if (!res.ok || !data.ok) {
                    showToast(data.error || 'Upload failed.', 'error');
                } else {
                    chatInput.value = '';
                    sendWs({
                        type: 'file-message',
                        storedName: data.attachmentStoredName,
                        recipientPeerId
                    });
                    showToast(`Shared ${data.attachmentName}`, 'success');
                }
            } catch (err) {
                showToast('Upload error: ' + err.message, 'error');
            } finally {
                chatAttachBtn.disabled = false;
                chatFileInput.value = '';
            }
        });
    }

    // Keyboard Shortcuts
    document.addEventListener('keydown', (e) => {
        if (['INPUT', 'TEXTAREA', 'SELECT'].includes(document.activeElement.tagName)) return;
        const k = e.key.toLowerCase();
        if (k === 'm') toggleMic();
        else if (k === 'v') toggleCam();
        else if (k === 'w' && window.ConnectlyWhiteboard) window.ConnectlyWhiteboard.toggle();
        else if (k === 'h') toggleHand();
        else if (k === 's') toggleScreenShare();
        else if (k === 'c') chatToggleBtn.click();
        else if (k === 'p') peopleToggleBtn.click();
    });

    function escapeHtml(s) {
        return String(s).replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
    }

    // Boot
    (async function boot() {
        if (window.ConnectlyWhiteboard) {
            window.ConnectlyWhiteboard.init(sendWs);
        }
        await initLocalMedia(prefCamDevice || undefined, prefMicDevice || undefined);
        connectWebSocket();
    })();
})();
