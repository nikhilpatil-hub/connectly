/**
 * Standalone Real-Time Team Chat Hub Client (Jakarta WebSocket 2.1 WebSocket + JDBC Persistence)
 */
(function () {
    const app = document.getElementById('chatHubApp');
    if (!app) return;

    const ctx = app.dataset.context || '';
    const roomCode = app.dataset.room || 'lobby-chat';
    const displayName = app.dataset.name || 'Guest';

    const messagesEl = document.getElementById('hubMessages');
    const statusEl = document.getElementById('hubStatus');
    const typingEl = document.getElementById('hubTyping');
    const onlineListEl = document.getElementById('hubOnlineList');
    const onlineCountEl = document.getElementById('hubOnlineCount');
    const form = document.getElementById('hubChatForm');
    const input = document.getElementById('hubChatInput');

    let ws = null;
    let myPeerId = null;
    const onlinePeers = new Map();
    const typingUsers = new Map();
    let typingSent = false;
    let typingTimer = null;

    function connect() {
        const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
        ws = new WebSocket(`${protocol}//${window.location.host}${ctx}/ws/meet/${encodeURIComponent(roomCode)}`);

        ws.addEventListener('open', () => {
            statusEl.textContent = `Live • Room #${roomCode}`;
            statusEl.style.color = '#34d399';
            ws.send(JSON.stringify({ type: 'join', mode: 'chat', displayName }));
        });

        ws.addEventListener('message', (e) => {
            let msg;
            try { msg = JSON.parse(e.data); } catch (err) { return; }

            if (msg.type === 'welcome') {
                myPeerId = msg.peerId;
                onlinePeers.clear();
                onlinePeers.set(myPeerId, { peerId: myPeerId, displayName: msg.displayName, avatarColor: msg.avatarColor });
                if (Array.isArray(msg.peers)) {
                    msg.peers.forEach(p => onlinePeers.set(p.peerId, p));
                }
                messagesEl.innerHTML = '';
                if (Array.isArray(msg.chatHistory) && msg.chatHistory.length) {
                    msg.chatHistory.forEach(appendMessage);
                } else {
                    const empty = document.createElement('div');
                    empty.className = 'chat-system';
                    empty.textContent = 'No messages in this channel yet. Say hello!';
                    messagesEl.appendChild(empty);
                }
                renderOnline();
            } else if (msg.type === 'peer-joined' && msg.peer) {
                onlinePeers.set(msg.peer.peerId, msg.peer);
                renderOnline();
            } else if (msg.type === 'peer-left') {
                onlinePeers.delete(msg.peerId);
                renderOnline();
            } else if (msg.type === 'chat') {
                appendMessage(msg);
            } else if (msg.type === 'typing') {
                if (msg.isTyping) {
                    clearTimeout(typingUsers.get(msg.peerId)?.timer);
                    typingUsers.set(msg.peerId, {
                        name: msg.displayName,
                        timer: setTimeout(() => { typingUsers.delete(msg.peerId); renderTyping(); }, 2800)
                    });
                } else {
                    typingUsers.delete(msg.peerId);
                }
                renderTyping();
            }
        });

        ws.addEventListener('close', () => {
            statusEl.textContent = 'Disconnected — refresh to reconnect';
            statusEl.style.color = '#f87171';
        });
    }

    function appendMessage(msg) {
        const placeholder = messagesEl.querySelector('.chat-system');
        if (placeholder) placeholder.remove();

        const row = document.createElement('div');
        row.className = 'hub-msg';

        const av = document.createElement('div');
        av.className = 'nav-avatar';
        av.style.width = '36px';
        av.style.height = '36px';
        av.style.background = msg.avatarColor || '#f97316';
        av.textContent = initialsOf(msg.senderName);

        const body = document.createElement('div');
        body.className = 'hub-msg-body';

        const meta = document.createElement('div');
        meta.className = 'hub-msg-meta';
        const name = document.createElement('strong');
        name.textContent = msg.senderName || 'Guest';
        const time = document.createElement('span');
        time.textContent = msg.time || '';
        meta.appendChild(name);
        meta.appendChild(time);

        const text = document.createElement('div');
        text.className = 'hub-msg-text';
        text.textContent = msg.content || '';

        body.appendChild(meta);
        body.appendChild(text);

        if (msg.attachmentStoredName) {
            const attWrap = document.createElement('div');
            attWrap.style.marginTop = '8px';
            const url = `${ctx}/api/attachment/${encodeURIComponent(msg.attachmentStoredName)}`;
            if (msg.isImage) {
                const a = document.createElement('a');
                a.href = url;
                a.target = '_blank';
                a.rel = 'noopener';
                const img = document.createElement('img');
                img.src = url;
                img.alt = msg.attachmentName || 'Image';
                img.style.cssText = 'max-width:260px; max-height:190px; border-radius:10px; border:1px solid var(--border); display:block;';
                a.appendChild(img);
                attWrap.appendChild(a);
            } else {
                const a = document.createElement('a');
                a.href = url;
                a.target = '_blank';
                a.rel = 'noopener';
                a.className = 'btn btn-secondary btn-sm';
                a.innerHTML = '<i class="fa-solid fa-paperclip"></i> ';
                const label = document.createElement('span');
                label.textContent = `${msg.attachmentName || 'File'} (${msg.attachmentSize || ''})`;
                a.appendChild(label);
                attWrap.appendChild(a);
            }
            body.appendChild(attWrap);
        }

        row.appendChild(av);
        row.appendChild(body);
        messagesEl.appendChild(row);
        messagesEl.scrollTop = messagesEl.scrollHeight;
    }

    function renderOnline() {
        const arr = Array.from(onlinePeers.values());
        onlineCountEl.textContent = String(arr.length);
        onlineListEl.innerHTML = '';
        arr.forEach(p => {
            const row = document.createElement('div');
            row.className = 'online-user';
            const av = document.createElement('div');
            av.className = 'nav-avatar';
            av.style.width = '28px';
            av.style.height = '28px';
            av.style.fontSize = '0.72rem';
            av.style.background = p.avatarColor || '#f97316';
            av.textContent = initialsOf(p.displayName);

            const nm = document.createElement('span');
            nm.textContent = p.displayName + (p.peerId === myPeerId ? ' (You)' : '');
            nm.style.overflow = 'hidden';
            nm.style.textOverflow = 'ellipsis';
            nm.style.whiteSpace = 'nowrap';

            const dot = document.createElement('span');
            dot.className = 'online-dot';

            row.appendChild(av);
            row.appendChild(nm);
            row.appendChild(dot);
            onlineListEl.appendChild(row);
        });
    }

    function renderTyping() {
        const names = Array.from(typingUsers.values()).map(v => v.name);
        typingEl.textContent = names.length ? `${names.join(', ')} typing...` : '';
    }

    form.addEventListener('submit', (e) => {
        e.preventDefault();
        const text = input.value.trim();
        if (!text || !ws || ws.readyState !== WebSocket.OPEN) return;
        ws.send(JSON.stringify({ type: 'chat', content: text, recipientPeerId: 'everyone' }));
        input.value = '';
        if (typingSent) {
            typingSent = false;
            ws.send(JSON.stringify({ type: 'typing', isTyping: false }));
        }
    });

    input.addEventListener('input', () => {
        if (!ws || ws.readyState !== WebSocket.OPEN) return;
        if (!typingSent && input.value.trim()) {
            typingSent = true;
            ws.send(JSON.stringify({ type: 'typing', isTyping: true }));
        }
        clearTimeout(typingTimer);
        typingTimer = setTimeout(() => {
            if (typingSent) {
                typingSent = false;
                ws.send(JSON.stringify({ type: 'typing', isTyping: false }));
            }
        }, 1500);
    });

    document.querySelectorAll('[data-hub-emoji]').forEach(btn => {
        btn.addEventListener('click', () => {
            input.value += btn.dataset.hubEmoji;
            input.focus();
        });
    });

    const attachBtn = document.getElementById('hubAttachBtn');
    const fileInput = document.getElementById('hubFileInput');
    if (attachBtn && fileInput) {
        attachBtn.addEventListener('click', () => fileInput.click());
        fileInput.addEventListener('change', async () => {
            const file = fileInput.files && fileInput.files[0];
            if (!file) return;
            const fd = new FormData();
            fd.append('roomCode', roomCode);
            fd.append('senderName', displayName);
            fd.append('caption', input.value.trim() || `Shared a file: ${file.name}`);
            fd.append('file', file);
            attachBtn.disabled = true;
            try {
                const res = await fetch(`${ctx}/api/upload-attachment`, { method: 'POST', body: fd });
                const data = await res.json();
                if (!res.ok || !data.ok) {
                    showToast(data.error || 'Upload failed.', 'error');
                } else {
                    input.value = '';
                    if (ws && ws.readyState === WebSocket.OPEN) {
                        ws.send(JSON.stringify({
                            type: 'file-message',
                            storedName: data.attachmentStoredName,
                            recipientPeerId: 'everyone'
                        }));
                    }
                    showToast(`Uploaded ${data.attachmentName}`, 'success');
                }
            } catch (err) {
                showToast('Upload error: ' + err.message, 'error');
            } finally {
                attachBtn.disabled = false;
                fileInput.value = '';
            }
        });
    }

    connect();
})();
