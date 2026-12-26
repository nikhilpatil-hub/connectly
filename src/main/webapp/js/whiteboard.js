/**
 * Connectly — Collaborative Real-Time Whiteboard (HTML5 Canvas + Jakarta WebSocket 2.1)
 * Supports Pen, Line, Rectangle, Circle, Eraser, Colors, Size, Undo, Clear, PNG Export,
 * and normalized coordinates (0..1) so strokes align accurately across all screen sizes!
 */
window.ConnectlyWhiteboard = (function () {
    let overlay, canvas, ctx2d, sendFn;
    let tool = 'pen';
    let color = '#111827';
    let size = 4;
    let drawing = false;
    let startX = 0, startY = 0;
    let currentPoints = [];
    let strokes = [];
    let initialized = false;

    function init(sendCallback) {
        sendFn = sendCallback;
        overlay = document.getElementById('whiteboardOverlay');
        canvas = document.getElementById('wbCanvas');
        if (!overlay || !canvas || initialized) return;
        initialized = true;
        ctx2d = canvas.getContext('2d');

        resizeCanvas();
        window.addEventListener('resize', resizeCanvas);

        // Tools
        overlay.querySelectorAll('[data-wb-tool]').forEach(btn => {
            btn.addEventListener('click', () => {
                tool = btn.dataset.wbTool;
                overlay.querySelectorAll('[data-wb-tool]').forEach(b => b.classList.toggle('active', b === btn));
            });
        });

        // Color swatches
        overlay.querySelectorAll('[data-wb-color]').forEach(dot => {
            dot.addEventListener('click', () => {
                color = dot.dataset.wbColor;
                document.getElementById('wbColorPicker').value = color;
                overlay.querySelectorAll('[data-wb-color]').forEach(d => d.classList.toggle('active', d === dot));
            });
        });
        document.getElementById('wbColorPicker').addEventListener('input', (e) => {
            color = e.target.value;
            overlay.querySelectorAll('[data-wb-color]').forEach(d => d.classList.remove('active'));
        });
        document.getElementById('wbSize').addEventListener('input', (e) => {
            size = Number(e.target.value) || 4;
        });

        document.getElementById('wbUndoBtn').addEventListener('click', () => {
            if (typeof sendFn === 'function') sendFn({ type: 'wb-undo' });
        });
        document.getElementById('wbClearBtn').addEventListener('click', () => {
            if (confirm('Clear the whiteboard for everyone?')) {
                if (typeof sendFn === 'function') sendFn({ type: 'wb-clear' });
            }
        });
        document.getElementById('wbSaveBtn').addEventListener('click', exportPng);
        document.getElementById('wbCloseBtn').addEventListener('click', () => toggle(false));

        // Pointer events (works smoothly on mouse & touch!)
        canvas.addEventListener('pointerdown', onPointerDown);
        canvas.addEventListener('pointermove', onPointerMove);
        canvas.addEventListener('pointerup', onPointerUp);
        canvas.addEventListener('pointerleave', onPointerUp);
    }

    function resizeCanvas() {
        if (!canvas || !canvas.parentElement) return;
        const rect = canvas.parentElement.getBoundingClientRect();
        if (rect.width < 10 || rect.height < 10) return;
        canvas.width = Math.floor(rect.width);
        canvas.height = Math.floor(rect.height);
        redrawAll();
    }

    function normPoint(e) {
        const rect = canvas.getBoundingClientRect();
        return {
            x: Number(((e.clientX - rect.left) / rect.width).toFixed(4)),
            y: Number(((e.clientY - rect.top) / rect.height).toFixed(4))
        };
    }

    function onPointerDown(e) {
        drawing = true;
        const pt = normPoint(e);
        startX = pt.x;
        startY = pt.y;
        currentPoints = [pt];
        if (canvas.setPointerCapture) canvas.setPointerCapture(e.pointerId);
    }

    function onPointerMove(e) {
        if (!drawing) return;
        const pt = normPoint(e);
        if (tool === 'pen' || tool === 'eraser') {
            currentPoints.push(pt);
            redrawAll();
            drawStroke({ tool, color, size, points: currentPoints });
        } else {
            redrawAll();
            drawStroke({ tool, color, size, x1: startX, y1: startY, x2: pt.x, y2: pt.y });
        }
    }

    function onPointerUp(e) {
        if (!drawing) return;
        drawing = false;
        const pt = normPoint(e);
        let stroke;
        if (tool === 'pen' || tool === 'eraser') {
            currentPoints.push(pt);
            stroke = { tool, color, size, points: currentPoints };
        } else {
            stroke = { tool, color, size, x1: startX, y1: startY, x2: pt.x, y2: pt.y };
        }
        strokes.push(stroke);
        redrawAll();
        if (typeof sendFn === 'function') {
            sendFn({ type: 'wb-stroke', stroke });
        }
        currentPoints = [];
    }

    function drawStroke(s) {
        if (!ctx2d || !canvas || !s) return;
        const w = canvas.width;
        const h = canvas.height;
        ctx2d.save();
        ctx2d.lineCap = 'round';
        ctx2d.lineJoin = 'round';
        ctx2d.lineWidth = s.size || 4;
        ctx2d.strokeStyle = s.tool === 'eraser' ? '#ffffff' : (s.color || '#111827');

        if ((s.tool === 'pen' || s.tool === 'eraser') && Array.isArray(s.points) && s.points.length) {
            ctx2d.beginPath();
            ctx2d.moveTo(s.points[0].x * w, s.points[0].y * h);
            for (let i = 1; i < s.points.length; i++) {
                ctx2d.lineTo(s.points[i].x * w, s.points[i].y * h);
            }
            ctx2d.stroke();
        } else if (s.tool === 'line') {
            ctx2d.beginPath();
            ctx2d.moveTo(s.x1 * w, s.y1 * h);
            ctx2d.lineTo(s.x2 * w, s.y2 * h);
            ctx2d.stroke();
        } else if (s.tool === 'rect') {
            ctx2d.strokeRect(s.x1 * w, s.y1 * h, (s.x2 - s.x1) * w, (s.y2 - s.y1) * h);
        } else if (s.tool === 'circle') {
            const rx = Math.abs((s.x2 - s.x1) * w) / 2;
            const ry = Math.abs((s.y2 - s.y1) * h) / 2;
            const cx = ((s.x1 + s.x2) / 2) * w;
            const cy = ((s.y1 + s.y2) / 2) * h;
            ctx2d.beginPath();
            ctx2d.ellipse(cx, cy, rx, ry, 0, 0, Math.PI * 2);
            ctx2d.stroke();
        }
        ctx2d.restore();
    }

    function redrawAll() {
        if (!ctx2d || !canvas) return;
        ctx2d.clearRect(0, 0, canvas.width, canvas.height);
        strokes.forEach(drawStroke);
    }

    function addRemoteStroke(stroke) {
        if (!stroke) return;
        strokes.push(stroke);
        drawStroke(stroke);
    }

    function syncSnapshot(list) {
        strokes = Array.isArray(list) ? list.slice() : [];
        redrawAll();
    }

    function clearLocal() {
        strokes = [];
        redrawAll();
    }

    function toggle(forceState) {
        if (!overlay) return false;
        const next = typeof forceState === 'boolean' ? forceState : !overlay.classList.contains('open');
        overlay.classList.toggle('open', next);
        const btn = document.getElementById('whiteboardBtn');
        if (btn) btn.classList.toggle('active', next);
        if (next) setTimeout(resizeCanvas, 30);
        return next;
    }

    function exportPng() {
        const tmp = document.createElement('canvas');
        tmp.width = canvas.width;
        tmp.height = canvas.height;
        const tctx = tmp.getContext('2d');
        tctx.fillStyle = '#ffffff';
        tctx.fillRect(0, 0, tmp.width, tmp.height);
        tctx.drawImage(canvas, 0, 0);
        const a = document.createElement('a');
        a.href = tmp.toDataURL('image/png');
        a.download = `connectly-whiteboard-${Date.now()}.png`;
        a.click();
    }

    return { init, addRemoteStroke, syncSnapshot, clearLocal, toggle };
})();
