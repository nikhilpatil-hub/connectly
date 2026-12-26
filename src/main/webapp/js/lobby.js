// Pre-join Lobby camera/mic preview & device selection

(function () {
    const videoEl = document.getElementById('lobbyVideo');
    const overlay = document.getElementById('lobbyAvatarOverlay');
    const camStatus = document.getElementById('lobbyCamStatus');
    const avatarCircle = document.getElementById('lobbyAvatarCircle');
    const micBtn = document.getElementById('lobbyMicBtn');
    const camBtn = document.getElementById('lobbyCamBtn');
    const micSelect = document.getElementById('lobbyMicSelect');
    const camSelect = document.getElementById('lobbyCamSelect');
    const nameInput = document.getElementById('displayName');
    const camOnInput = document.getElementById('camOnInput');
    const micOnInput = document.getElementById('micOnInput');
    const camDeviceInput = document.getElementById('camDeviceInput');
    const micDeviceInput = document.getElementById('micDeviceInput');
    const lobbyForm = document.getElementById('lobbyForm');

    let stream = null;
    let camEnabled = true;
    let micEnabled = true;

    function updateAvatar() {
        if (avatarCircle && nameInput) {
            avatarCircle.textContent = initialsOf(nameInput.value || 'Guest');
        }
    }
    if (nameInput) {
        updateAvatar();
        nameInput.addEventListener('input', updateAvatar);
    }

    function updateUI() {
        micBtn.classList.toggle('off', !micEnabled);
        micBtn.innerHTML = micEnabled
            ? '<i class="fa-solid fa-microphone"></i>'
            : '<i class="fa-solid fa-microphone-slash"></i>';

        camBtn.classList.toggle('off', !camEnabled);
        camBtn.innerHTML = camEnabled
            ? '<i class="fa-solid fa-video"></i>'
            : '<i class="fa-solid fa-video-slash"></i>';

        const hasLiveVideo = stream && stream.getVideoTracks().some(t => t.enabled && t.readyState === 'live');
        overlay.classList.toggle('hidden', Boolean(camEnabled && hasLiveVideo));
        if (!camEnabled) {
            camStatus.textContent = 'Camera is off';
        }
        camOnInput.value = String(camEnabled);
        micOnInput.value = String(micEnabled);
    }

    async function loadDevices() {
        if (!navigator.mediaDevices || !navigator.mediaDevices.enumerateDevices) return;
        try {
            const devices = await navigator.mediaDevices.enumerateDevices();
            const mics = devices.filter(d => d.kind === 'audioinput');
            const cams = devices.filter(d => d.kind === 'videoinput');

            if (mics.length) {
                micSelect.innerHTML = mics.map((d, i) =>
                    `<option value="${d.deviceId}">${d.label || 'Microphone ' + (i + 1)}</option>`
                ).join('');
            }
            if (cams.length) {
                camSelect.innerHTML = cams.map((d, i) =>
                    `<option value="${d.deviceId}">${d.label || 'Camera ' + (i + 1)}</option>`
                ).join('');
            }
        } catch (err) {
            console.warn('Device enumeration skipped:', err);
        }
    }

    async function startPreview(videoId, audioId) {
        if (stream) {
            stream.getTracks().forEach(t => t.stop());
            stream = null;
        }
        if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
            camEnabled = false;
            micEnabled = false;
            camStatus.textContent = 'No camera/mic API available (use HTTPS or localhost). You can still join & chat!';
            updateUI();
            return;
        }
        const constraints = {
            video: videoId ? { deviceId: { exact: videoId } } : true,
            audio: audioId ? { deviceId: { exact: audioId } } : true
        };
        try {
            stream = await navigator.mediaDevices.getUserMedia(constraints);
            videoEl.srcObject = stream;
            stream.getVideoTracks().forEach(t => (t.enabled = camEnabled));
            stream.getAudioTracks().forEach(t => (t.enabled = micEnabled));
            await loadDevices();
            updateUI();
        } catch (err) {
            // Try audio-only fallback
            try {
                stream = await navigator.mediaDevices.getUserMedia({ video: false, audio: true });
                camEnabled = false;
                camStatus.textContent = 'No camera detected — joining with microphone only.';
                await loadDevices();
            } catch (err2) {
                camEnabled = false;
                micEnabled = false;
                camStatus.textContent = 'Camera & mic unavailable — you can still join in listen & chat mode!';
            }
            updateUI();
        }
    }

    micBtn.addEventListener('click', () => {
        micEnabled = !micEnabled;
        if (stream) stream.getAudioTracks().forEach(t => (t.enabled = micEnabled));
        updateUI();
    });

    camBtn.addEventListener('click', () => {
        camEnabled = !camEnabled;
        if (stream) stream.getVideoTracks().forEach(t => (t.enabled = camEnabled));
        updateUI();
    });

    micSelect.addEventListener('change', () => {
        micDeviceInput.value = micSelect.value;
        startPreview(camSelect.value || undefined, micSelect.value || undefined);
    });

    camSelect.addEventListener('change', () => {
        camDeviceInput.value = camSelect.value;
        startPreview(camSelect.value || undefined, micSelect.value || undefined);
    });

    if (lobbyForm) {
        lobbyForm.addEventListener('submit', () => {
            camDeviceInput.value = camSelect.value || '';
            micDeviceInput.value = micSelect.value || '';
            if (stream) {
                stream.getTracks().forEach(t => t.stop());
            }
        });
    }

    window.addEventListener('beforeunload', () => {
        if (stream) stream.getTracks().forEach(t => t.stop());
    });

    startPreview();
})();
