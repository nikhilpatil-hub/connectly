// Shared UI helpers for Connectly

function openModal(id) {
    const el = document.getElementById(id);
    if (el) el.classList.add('open');
}

function closeModal(id) {
    const el = document.getElementById(id);
    if (el) el.classList.remove('open');
}

// Close modal on backdrop click or Escape
document.addEventListener('click', (e) => {
    if (e.target.classList && e.target.classList.contains('modal-backdrop')) {
        e.target.classList.remove('open');
    }
});

document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
        document.querySelectorAll('.modal-backdrop.open').forEach(m => m.classList.remove('open'));
    }
});

function showToast(message, type = 'info', duration = 3500) {
    let container = document.getElementById('flashContainer');
    if (!container) {
        container = document.createElement('div');
        container.id = 'flashContainer';
        container.className = 'flash-container';
        document.body.appendChild(container);
    }
    const toast = document.createElement('div');
    toast.className = `flash-toast ${type}`;
    const icon = type === 'success' ? 'fa-circle-check' : type === 'error' ? 'fa-circle-exclamation' : 'fa-circle-info';
    const color = type === 'success' ? 'var(--green)' : type === 'error' ? 'var(--red)' : 'var(--blue)';
    const iEl = document.createElement('i');
    iEl.className = `fa-solid ${icon}`;
    iEl.style.color = color;

    const span = document.createElement('span');
    span.textContent = message;

    const closeBtn = document.createElement('button');
    closeBtn.className = 'flash-close';
    closeBtn.innerHTML = '&times;';
    closeBtn.onclick = () => toast.remove();

    toast.appendChild(iEl);
    toast.appendChild(span);
    toast.appendChild(closeBtn);
    container.appendChild(toast);

    setTimeout(() => {
        toast.style.transition = 'opacity 0.25s ease';
        toast.style.opacity = '0';
        setTimeout(() => toast.remove(), 260);
    }, duration);
}

function copyInvite(path) {
    const fullUrl = path.startsWith('http') ? path : window.location.origin + path;
    if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(fullUrl)
            .then(() => showToast('Invite link copied to clipboard!', 'success'))
            .catch(() => fallbackCopy(fullUrl));
    } else {
        fallbackCopy(fullUrl);
    }
}

function fallbackCopy(text) {
    const ta = document.createElement('textarea');
    ta.value = text;
    ta.style.position = 'fixed';
    ta.style.opacity = '0';
    document.body.appendChild(ta);
    ta.select();
    try {
        document.execCommand('copy');
        showToast('Invite link copied to clipboard!', 'success');
    } catch (e) {
        showToast('Link: ' + text, 'info', 5000);
    }
    ta.remove();
}

function initialsOf(name) {
    const clean = (name || 'Guest').trim();
    const parts = clean.split(/\s+/);
    if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase();
    return clean.substring(0, Math.min(2, clean.length)).toUpperCase();
}

// Auto-dismiss server-rendered flash toasts
document.addEventListener('DOMContentLoaded', () => {
    document.querySelectorAll('#flashContainer .flash-toast').forEach((el) => {
        setTimeout(() => {
            el.style.transition = 'opacity 0.3s ease';
            el.style.opacity = '0';
            setTimeout(() => el.remove(), 300);
        }, 4200);
    });
});
