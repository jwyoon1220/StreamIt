// ── State ─────────────────────────────────────────────────────────────────
const state = {
    user:  JSON.parse(localStorage.getItem('user')) || null,
    theme: localStorage.getItem('theme') || 'auto',
    lang:  localStorage.getItem('lang')  || 'ko'
};

// ── Toast System ──────────────────────────────────────────────────────────
const Toast = (() => {
    let container = null;

    const ICONS = {
        success: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#10b981" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M20 6L9 17l-5-5"/></svg>`,
        danger:  `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#ef4444" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>`,
        info:    `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#6366f1" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="10"/><line x1="12" y1="16" x2="12" y2="12"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>`,
        warning: `<svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#f59e0b" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"><path d="M10.29 3.86L1.82 18a2 2 0 001.71 3h16.94a2 2 0 001.71-3L13.71 3.86a2 2 0 00-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>`
    };

    function getContainer() {
        if (!container) {
            container = document.createElement('div');
            container.id = 'toast-container';
            document.body.appendChild(container);
        }
        return container;
    }

    function dismiss(el) {
        el.classList.add('dismissing');
        el.addEventListener('animationend', () => el.remove(), { once: true });
    }

    function show(message, type = 'info', duration = 4500) {
        const c = getContainer();
        const toast = document.createElement('div');
        toast.className = `toast toast-${type}`;
        toast.setAttribute('role', 'alert');
        const icon = document.createElement('span');
        icon.className = 'toast-icon';
        icon.setAttribute('aria-hidden', 'true');
        icon.innerHTML = ICONS[type] || ''; // trusted hardcoded SVG constants
        const body = document.createElement('span');
        body.className = 'toast-body';
        body.textContent = message;
        const closeBtn = document.createElement('button');
        closeBtn.className = 'toast-close';
        closeBtn.setAttribute('aria-label', '닫기');
        closeBtn.textContent = '×';
        toast.appendChild(icon);
        toast.appendChild(body);
        toast.appendChild(closeBtn);
        closeBtn.addEventListener('click', () => dismiss(toast));
        c.appendChild(toast);
        if (duration > 0) setTimeout(() => { if (toast.isConnected) dismiss(toast); }, duration);
        return toast;
    }

    return { show };
})();

// ── API Helper ────────────────────────────────────────────────────────────
async function apiRequest(method, path, body = null) {
    const config = {
        method,
        headers: { 'Content-Type': 'application/json' },
        ...(body ? { body: JSON.stringify(body) } : {})
    };

    let response = await fetch(path, config);

    if (response.status === 401 && path !== '/api/v1/auth/login' && path !== '/api/v1/auth/refresh') {
        try {
            const refreshRes = await fetch('/api/v1/auth/refresh', { method: 'POST', headers: { 'Content-Type': 'application/json' } });
            if (refreshRes.ok) {
                const d = await refreshRes.json();
                state.user = { userId: d.data.userId, role: d.data.role };
                localStorage.setItem('user', JSON.stringify(state.user));
                response = await fetch(path, config);
            } else {
                logout(); return null;
            }
        } catch { logout(); return null; }
    }

    const result = await response.json();
    if (!response.ok) throw new Error(result.error?.message || result.message || '요청 처리 중 오류가 발생했습니다.');
    return result;
}

// ── Button loading ────────────────────────────────────────────────────────
function setButtonLoading(btn, loading, text = '처리 중...') {
    if (!btn) return;
    if (loading) {
        btn._savedHtml = btn.innerHTML;
        const spinner = document.createElement('span');
        spinner.className = 'btn-spinner';
        spinner.setAttribute('aria-hidden', 'true');
        btn.innerHTML = '';
        btn.appendChild(spinner);
        btn.appendChild(document.createTextNode(text));
        btn.disabled = true;
    } else {
        if (btn._savedHtml != null) btn.innerHTML = btn._savedHtml;
        btn.disabled = false;
    }
}

// ── Inline alert ──────────────────────────────────────────────────────────
function showAlert(containerId, message, type = 'danger') {
    const el = document.getElementById(containerId);
    if (!el) return;
    const div = document.createElement('div');
    div.className = `alert alert-${type}`;
    div.setAttribute('role', 'alert');
    div.textContent = message;
    el.innerHTML = '';
    el.appendChild(div);
    el.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}
function clearAlert(containerId) {
    const el = document.getElementById(containerId);
    if (el) el.innerHTML = '';
}

// ── XSS-safe escaping ─────────────────────────────────────────────────────
function escHtml(str) {
    return String(str ?? '').replace(/[&<>"']/g, c =>
        ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c])
    );
}

// ── Logout ────────────────────────────────────────────────────────────────
function logout() {
    fetch('/api/v1/auth/logout', { method: 'POST', headers: { 'Content-Type': 'application/json' } }).catch(() => {});
    state.user = null;
    localStorage.removeItem('user');
    window.location.href = '/';
}

// ── Theme ─────────────────────────────────────────────────────────────────
function initTheme() {
    const html = document.documentElement;
    if (state.theme === 'auto') {
        html.setAttribute('data-theme', window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');
    } else {
        html.setAttribute('data-theme', state.theme);
    }
    updateThemeIcon();
}

function toggleTheme() {
    state.theme = state.theme === 'dark' ? 'light' : state.theme === 'light' ? 'auto' : 'dark';
    localStorage.setItem('theme', state.theme);
    initTheme();
}

function updateThemeIcon() {
    const btn = document.getElementById('theme-toggle');
    if (!btn) return;
    const map = {
        dark:  { title: '현재: 다크 모드 (클릭 → 라이트)',  svg: `<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/></svg>` },
        light: { title: '현재: 라이트 모드 (클릭 → 자동)', svg: `<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="5"/><line x1="12" y1="1" x2="12" y2="3"/><line x1="12" y1="21" x2="12" y2="23"/><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"/><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"/><line x1="1" y1="12" x2="3" y2="12"/><line x1="21" y1="12" x2="23" y2="12"/><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"/><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"/></svg>` },
        auto:  { title: '현재: 시스템 자동 (클릭 → 다크)', svg: `<svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="3" width="20" height="14" rx="2"/><line x1="8" y1="21" x2="16" y2="21"/><line x1="12" y1="17" x2="12" y2="21"/></svg>` }
    };
    const { title, svg } = map[state.theme] || map.auto;
    btn.title = title;
    btn.innerHTML = svg;
}

// ── Auth UI ───────────────────────────────────────────────────────────────
function updateAuthUI() {
    const isAdmin = state.user && (state.user.role === 'ROLE_ADMIN' || state.user.role === 'ROLE_SUPER_ADMIN');
    document.querySelectorAll('.admin-only').forEach(el => el.style.display = isAdmin ? '' : 'none');
    document.querySelectorAll('.auth-only').forEach(el => {
        el.style.display = state.user ? '' : 'none';
        if (state.user && el.classList.contains('user-badge')) {
            const id = state.user.userId;
            el.textContent = id.length > 22 ? id.slice(0, 19) + '…' : id;
            el.title = id;
        }
    });
    document.querySelectorAll('.unauth-only').forEach(el => el.style.display = state.user ? 'none' : '');
    const isStreamer = state.user && state.user.role === 'ROLE_STREAMER';
    document.querySelectorAll('.streamer-only').forEach(el => el.style.display = isStreamer ? '' : 'none');
}

// ── Password visibility toggle ────────────────────────────────────────────
const EYE_OPEN  = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"/><circle cx="12" cy="12" r="3"/></svg>`;
const EYE_SLASH = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19m-6.72-1.07a3 3 0 1 1-4.24-4.24"/><line x1="1" y1="1" x2="23" y2="23"/></svg>`;

function initPasswordToggles() {
    document.querySelectorAll('[data-action="toggle-password"]').forEach(btn => {
        btn.innerHTML = EYE_OPEN;
        btn.addEventListener('click', () => {
            const input = document.getElementById(btn.dataset.target);
            if (!input) return;
            const show = input.type === 'password';
            input.type = show ? 'text' : 'password';
            btn.innerHTML = show ? EYE_SLASH : EYE_OPEN;
            btn.setAttribute('aria-label', show ? '비밀번호 숨기기' : '비밀번호 표시');
        });
    });
}

// ── Password strength ─────────────────────────────────────────────────────
function initPasswordStrength() {
    const input = document.getElementById('auth-password');
    const fill  = document.getElementById('pw-strength-fill');
    const hint  = document.getElementById('pw-hint');
    if (!input || !fill) return;

    input.addEventListener('input', () => {
        const pw = input.value;
        const checks = {
            len:     pw.length >= 12,
            upper:   /[A-Z]/.test(pw),
            lower:   /[a-z]/.test(pw),
            digit:   /[0-9]/.test(pw),
            special: /[^A-Za-z0-9]/.test(pw)
        };
        const score = Object.values(checks).filter(Boolean).length;
        const colors = ['', '#ef4444', '#f59e0b', '#f59e0b', '#10b981', '#10b981'];
        const widths  = ['0%', '20%', '40%', '60%', '85%', '100%'];

        fill.style.width = pw ? widths[score] : '0%';
        fill.style.backgroundColor = pw ? (colors[score] || '') : '';

        if (hint) {
            if (!pw) {
                hint.style.color = '';
                hint.textContent = '12자 이상, 대소문자 · 숫자 · 특수문자 포함';
            } else {
                const missing = [];
                if (!checks.len)     missing.push('12자 이상');
                if (!checks.upper)   missing.push('대문자');
                if (!checks.lower)   missing.push('소문자');
                if (!checks.digit)   missing.push('숫자');
                if (!checks.special) missing.push('특수문자');
                if (missing.length === 0) {
                    hint.style.color = '#10b981';
                    hint.textContent = '안전한 비밀번호입니다.';
                } else {
                    hint.style.color = '';
                    hint.textContent = `필요: ${missing.join(' · ')}`;
                }
            }
        }
    });
}

// ── OTP Countdown ─────────────────────────────────────────────────────────
let _otpInterval = null;

function startOtpCountdown(totalSeconds = 300) {
    clearInterval(_otpInterval);

    const codeGroup  = document.getElementById('group-code');
    const timerEl    = document.getElementById('otp-timer');
    const resendBtn  = document.getElementById('otp-resend-btn');

    if (codeGroup) {
        codeGroup.classList.add('visible');
        setTimeout(() => document.getElementById('auth-code')?.focus(), 150);
    }
    if (resendBtn) resendBtn.disabled = true;

    // Resend becomes active at 30s remaining (matching server cooldown: 270s elapsed)
    const resendEnableAt = totalSeconds - 270;
    let remaining = totalSeconds;

    const tick = () => {
        if (!timerEl) return;
        const m = String(Math.floor(remaining / 60)).padStart(2, '0');
        const s = String(remaining % 60).padStart(2, '0');
        timerEl.textContent = remaining > 0 ? `${m}:${s} 남음` : '만료됨 — 재전송 필요';
        timerEl.classList.toggle('expired', remaining <= 0);

        const elapsed = totalSeconds - remaining;
        if (resendBtn) resendBtn.disabled = elapsed < resendEnableAt && remaining > 0;

        if (remaining <= 0) { clearInterval(_otpInterval); return; }
        remaining--;
    };

    tick();
    _otpInterval = setInterval(tick, 1000);
}

// ── Auth form handlers ────────────────────────────────────────────────────
window.switchAuthTab = function(tab) {
    window.location.href = tab === 'login' ? '/login' : '/signup';
};

window.requestVerificationCode = async function() {
    const emailInput = document.getElementById('auth-email');
    const btn        = document.querySelector('[data-action="request-verification-code"]');
    const email      = emailInput?.value.trim();

    clearAlert('auth-alert-container');
    if (!email || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
        showAlert('auth-alert-container', '올바른 이메일 주소를 입력해 주세요.', 'danger');
        emailInput?.focus();
        return;
    }

    if (btn) { btn.textContent = '발송 중...'; btn.disabled = true; }

    try {
        await apiRequest('POST', '/api/v1/auth/verify-email/request', { email });
        Toast.show('인증 코드가 이메일로 발송되었습니다. 5분 내에 입력해 주세요.', 'success');
        if (emailInput) emailInput.readOnly = true;
        startOtpCountdown(300);
        if (btn) { btn.textContent = '발송됨 ✓'; }
    } catch (err) {
        showAlert('auth-alert-container', err.message, 'danger');
        if (btn) { btn.textContent = '인증 요청'; btn.disabled = false; }
    }
};

window.handleAuthSubmit = async function(e) {
    e.preventDefault();
    const formType  = e.target.dataset.type;
    const submitBtn = e.target.querySelector('[type="submit"]');
    const email     = document.getElementById('auth-email')?.value.trim();
    const password  = document.getElementById('auth-password')?.value;

    clearAlert('auth-alert-container');

    if (formType === 'login') {
        setButtonLoading(submitBtn, true, '로그인 중...');
        try {
            const data = await apiRequest('POST', '/api/v1/auth/login', { email, password });
            state.user = { userId: data.data.userId, role: data.data.role };
            localStorage.setItem('user', JSON.stringify(state.user));
            if (data.data.chzzkChannelId) localStorage.setItem('chzzkId', data.data.chzzkChannelId);
            const isAdmin = state.user.role === 'ROLE_ADMIN' || state.user.role === 'ROLE_SUPER_ADMIN';
            window.location.href = isAdmin ? '/admin-dashboard' : '/';
        } catch (err) {
            showAlert('auth-alert-container', err.message, 'danger');
            setButtonLoading(submitBtn, false);
        }
    } else {
        const code  = document.getElementById('auth-code')?.value.trim();
        const name  = document.getElementById('auth-name')?.value.trim();
        const chzzk = document.getElementById('auth-chzzk')?.value.trim();

        if (!code || code.length !== 6) {
            showAlert('auth-alert-container', '6자리 인증 코드를 입력해 주세요.', 'danger');
            document.getElementById('auth-code')?.focus();
            return;
        }
        if (!name) {
            showAlert('auth-alert-container', '닉네임을 입력해 주세요.', 'danger');
            document.getElementById('auth-name')?.focus();
            return;
        }
        if (!chzzk || !/^https:\/\/chzzk\.naver\.com\/[0-9a-f]{32}$/.test(chzzk)) {
            showAlert('auth-alert-container', '올바른 치지직 채널 URL을 입력해 주세요.<br>예: https://chzzk.naver.com/60fb5e10c853547eb68a0eac79863a7d', 'danger');
            document.getElementById('auth-chzzk')?.focus();
            return;
        }

        setButtonLoading(submitBtn, true, '가입 처리 중...');
        try {
            await apiRequest('POST', '/api/v1/auth/signup', { email, verificationCode: code, password, name, chzzkChannelUrl: chzzk });
            clearInterval(_otpInterval);
            Toast.show('회원가입이 완료되었습니다! 로그인 페이지로 이동합니다.', 'success', 2200);
            setTimeout(() => window.location.href = '/login', 2000);
        } catch (err) {
            showAlert('auth-alert-container', err.message, 'danger');
            setButtonLoading(submitBtn, false);
        }
    }
};

window.handleAdminLogin = async function(e) {
    e.preventDefault();
    const submitBtn = e.target.querySelector('[type="submit"]');
    const email     = document.getElementById('admin-email')?.value.trim();
    const password  = document.getElementById('admin-password')?.value;

    clearAlert('admin-alert-container');
    setButtonLoading(submitBtn, true, '인증 중...');

    try {
        const data = await apiRequest('POST', '/api/v1/auth/login', { email, password });
        state.user = { userId: data.data.userId, role: data.data.role };
        localStorage.setItem('user', JSON.stringify(state.user));
        const isAdmin = state.user.role === 'ROLE_ADMIN' || state.user.role === 'ROLE_SUPER_ADMIN';
        if (isAdmin) {
            window.location.href = '/admin-dashboard';
        } else {
            logout();
            showAlert('admin-alert-container', '관리자 권한이 없는 계정입니다.', 'danger');
        }
    } catch (err) {
        showAlert('admin-alert-container', err.message, 'danger');
        setButtonLoading(submitBtn, false);
    }
};

window.handleCreateInvitation = async function(e) {
    e.preventDefault();
    const submitBtn = e.target.querySelector('[type="submit"]');
    const email     = document.getElementById('invite-email')?.value.trim();
    const role      = document.getElementById('invite-role')?.value;

    clearAlert('invitation-alert-container');
    setButtonLoading(submitBtn, true, '발송 중...');

    try {
        await apiRequest('POST', '/api/v1/admin/invitations', { inviteeEmail: email, role });
        Toast.show('초대 토큰이 생성되었습니다. 서버 콘솔 로그를 확인해 주세요.', 'success');
        e.target.reset();
    } catch (err) {
        showAlert('invitation-alert-container', err.message, 'danger');
    } finally {
        setButtonLoading(submitBtn, false);
    }
};

window.handleBreachSubmit = async function(e) {
    e.preventDefault();
    const submitBtn = e.target.querySelector('[type="submit"]');
    const reason    = document.getElementById('breach-reason')?.value;
    const details   = document.getElementById('breach-details')?.value;

    clearAlert('dashboard-alert-container');
    setButtonLoading(submitBtn, true, '발송 중...');

    try {
        const res = await apiRequest('POST', '/api/v1/admin/breach-notification', { incidentTitle: reason, incidentDetails: details });
        Toast.show(`비상 알림이 총 ${res.data.notified}명에게 전송되었습니다.`, 'success', 7000);
        e.target.reset();
    } catch (err) {
        showAlert('dashboard-alert-container', `알림 전송 실패: ${err.message}`, 'danger');
    } finally {
        setButtonLoading(submitBtn, false);
    }
};

window.handleApproveUser = async function(userId) {
    clearAlert('dashboard-alert-container');
    try {
        await apiRequest('PATCH', `/api/v1/admin/users/${userId}/approve`);
        Toast.show(`${userId} 승인 완료`, 'success', 3000);
        loadPendingUsers();
    } catch (err) {
        showAlert('dashboard-alert-container', `승인 실패: ${err.message}`, 'danger');
    }
};

async function loadPendingUsers() {
    const container = document.getElementById('pending-users-list');
    if (!container) return;

    container.innerHTML = Array(3).fill('<div class="skeleton-row"></div>').join('');

    try {
        const res   = await apiRequest('GET', '/api/v1/admin/users/pending');
        const users = res?.data || [];

        if (users.length === 0) {
            container.innerHTML = `<div class="empty-state">대기 중인 가입 승인 요청이 없습니다.</div>`;
            return;
        }

        container.innerHTML = users.map(u => `
            <div class="pending-user-row">
                <div class="pending-user-info">
                    <strong class="pending-user-name">${escHtml(u.displayName || '-')}</strong>
                    <span class="pending-user-email">${escHtml(u.email)}</span>
                    <span class="badge badge-warning" style="font-size:0.68rem; margin-top:0.1rem;">${escHtml(u.role)}</span>
                </div>
                <button class="btn btn-primary" style="font-size:0.78rem; padding:0.32rem 0.75rem; white-space:nowrap;"
                    data-action="approve-user" data-user-id="${escHtml(u.id)}">승인</button>
            </div>
        `).join('');
    } catch (err) {
        container.innerHTML = `<div style="color:var(--danger); padding:0.75rem; font-size:0.88rem;">목록 조회 실패: ${escHtml(err.message)}</div>`;
    }
}

// ── Language system ───────────────────────────────────────────────────────
function initLang() {
    document.documentElement.classList.toggle('lang-en', state.lang === 'en');
    updateLangBtn();
}

function toggleLang() {
    state.lang = state.lang === 'ko' ? 'en' : 'ko';
    localStorage.setItem('lang', state.lang);
    document.documentElement.classList.toggle('lang-en', state.lang === 'en');
    updateLangBtn();
}

function updateLangBtn() {
    const btn = document.getElementById('lang-toggle');
    if (!btn) return;
    btn.textContent = state.lang === 'ko' ? 'EN' : '한';
    btn.title = state.lang === 'ko' ? 'Switch to English' : '한국어로 보기';
}

// ── Hamburger menu ────────────────────────────────────────────────────────
function toggleHamburger() {
    const nav       = document.querySelector('.nav-links');
    const hamburger = document.getElementById('hamburger');
    nav?.classList.toggle('open');
    hamburger?.classList.toggle('open');
}

// ── Init ──────────────────────────────────────────────────────────────────
document.addEventListener('DOMContentLoaded', () => {
    initTheme();
    initLang();
    updateAuthUI();
    initPasswordToggles();
    initPasswordStrength();

    if (document.getElementById('pending-users-list')) loadPendingUsers();

    // Global click delegation
    document.body.addEventListener('click', e => {
        const btn = e.target.closest('[data-action]');
        if (!btn) return;
        switch (btn.dataset.action) {
            case 'toggle-theme':              toggleTheme(); break;
            case 'toggle-lang':               toggleLang(); break;
            case 'logout':                    logout(); break;
            case 'hamburger':                 toggleHamburger(); break;
            case 'switch-auth-tab':           switchAuthTab(btn.dataset.tab); break;
            case 'request-verification-code': requestVerificationCode(); break;
            case 'otp-resend':                requestVerificationCode(); break;
            case 'approve-user':              handleApproveUser(btn.dataset.userId); break;
        }
    });

    // Form submissions
    document.getElementById('auth-form')?.addEventListener('submit', handleAuthSubmit);
    document.getElementById('admin-login-form')?.addEventListener('submit', handleAdminLogin);
    document.getElementById('invitation-form')?.addEventListener('submit', handleCreateInvitation);
    document.getElementById('breach-form')?.addEventListener('submit', handleBreachSubmit);

    // Close mobile nav on outside click
    document.addEventListener('click', e => {
        if (!e.target.closest('.navbar')) {
            document.querySelector('.nav-links')?.classList.remove('open');
            document.getElementById('hamburger')?.classList.remove('open');
        }
    }, true);
});
