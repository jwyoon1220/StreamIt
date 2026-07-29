import os

app_js_path = "c:\\Users\\me\\IdeaProjects\\StreamIt\\web\\src\\main\\resources\\static\\js\\app.js"

content = """// ── State Management ──────────────────────────────────────────────────────
const state = {
    user: JSON.parse(localStorage.getItem('user')) || null, // { userId, role }
    theme: localStorage.getItem('theme') || 'auto'
};

// ── Helper functions for API calls ────────────────────────────────────────
async function apiRequest(method, path, body = null) {
    const headers = { 'Content-Type': 'application/json' };
    const config = { method, headers };
    if (body) {
        config.body = JSON.stringify(body);
    }
    
    let response = await fetch(path, config);
    
    if (response.status === 401 && path !== '/api/v1/auth/login' && path !== '/api/v1/auth/refresh') {
        try {
            const refreshRes = await fetch('/api/v1/auth/refresh', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' }
            });
            if (refreshRes.ok) {
                const data = await refreshRes.json();
                state.user = {
                    userId: data.data.userId,
                    role: data.data.role
                };
                localStorage.setItem('user', JSON.stringify(state.user));
                response = await fetch(path, config);
            } else {
                logout();
            }
        } catch (e) {
            logout();
        }
    }
    
    const result = await response.json();
    if (!response.ok) {
        throw new Error(result.error?.message || result.message || 'API request failed');
    }
    return result;
}

function logout() {
    fetch('/api/v1/auth/logout', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' }
    }).catch(err => console.error('Logout error', err));
    
    state.user = null;
    localStorage.removeItem('user');
    window.location.href = '/';
}

// ── Theme System ──────────────────────────────────────────────────────────
function initTheme() {
    const html = document.documentElement;
    const applyTheme = (themeName) => {
        if (themeName === 'auto') {
            const systemDark = window.matchMedia('(prefers-color-scheme: dark)').matches;
            html.setAttribute('data-theme', systemDark ? 'dark' : 'light');
        } else {
            html.setAttribute('data-theme', themeName);
        }
    };
    
    applyTheme(state.theme);
    updateThemeIcon();
}

function toggleTheme() {
    if (state.theme === 'dark') state.theme = 'light';
    else if (state.theme === 'light') state.theme = 'auto';
    else state.theme = 'dark';
    
    localStorage.setItem('theme', state.theme);
    initTheme();
}

function updateThemeIcon() {
    const btn = document.getElementById('theme-toggle');
    if (!btn) return;
    if (state.theme === 'dark') {
        btn.setAttribute('title', '현재: 다크 모드 (클릭 시 라이트 모드)');
        btn.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"></path></svg>`;
    } else if (state.theme === 'light') {
        btn.setAttribute('title', '현재: 라이트 모드 (클릭 시 자동 모드)');
        btn.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="5"></circle><line x1="12" y1="1" x2="12" y2="3"></line><line x1="12" y1="21" x2="12" y2="23"></line><line x1="4.22" y1="4.22" x2="5.64" y2="5.64"></line><line x1="18.36" y1="18.36" x2="19.78" y2="19.78"></line><line x1="1" y1="12" x2="3" y2="12"></line><line x1="21" y1="12" x2="23" y2="12"></line><line x1="4.22" y1="19.78" x2="5.64" y2="18.36"></line><line x1="18.36" y1="5.64" x2="19.78" y2="4.22"></line></svg>`;
    } else {
        btn.setAttribute('title', '현재: 시스템 자동 모드 (클릭 시 다크 모드)');
        btn.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="2" y="3" width="20" height="14" rx="2" ry="2"></rect><line x1="8" y1="21" x2="16" y2="21"></line><line x1="12" y1="17" x2="12" y2="21"></line></svg>`;
    }
}

// ── UI Updates ────────────────────────────────────────────────────────────
function updateAuthUI() {
    const isAdmin = state.user && (state.user.role === 'ROLE_ADMIN' || state.user.role === 'ROLE_SUPER_ADMIN');
    
    document.querySelectorAll('.admin-only').forEach(el => {
        el.style.display = isAdmin ? '' : 'none';
    });
    
    document.querySelectorAll('.auth-only').forEach(el => {
        el.style.display = state.user ? '' : 'none';
        if (el.classList.contains('user-badge')) {
            el.textContent = `${state.user.userId} (${isAdmin ? '관리자' : '일반'})`;
        }
    });
    
    document.querySelectorAll('.unauth-only').forEach(el => {
        el.style.display = state.user ? 'none' : '';
    });
}

// ── Event Handlers ────────────────────────────────────────────────────────
window.switchAuthTab = function(tab) {
    if (tab === 'login') window.location.href = '/login';
    else window.location.href = '/signup';
};

window.requestVerificationCode = async function() {
    const email = document.getElementById('auth-email').value;
    const alertContainer = document.getElementById('auth-alert-container');
    
    if (!email || !email.includes('@')) {
        alertContainer.innerHTML = `<div class="alert alert-danger" style="display: block;">올바른 이메일 주소를 입력해 주세요.</div>`;
        return;
    }
    
    try {
        await apiRequest('POST', '/api/v1/auth/verify-email/request', { email });
        alertContainer.innerHTML = `<div class="alert alert-success" style="display: block;">이메일로 인증 코드가 발송되었습니다. (서버 콘솔 출력을 확인해 주세요!)</div>`;
    } catch (e) {
        alertContainer.innerHTML = `<div class="alert alert-danger" style="display: block;">${e.message}</div>`;
    }
};

window.handleAuthSubmit = async function(e) {
    e.preventDefault();
    const formType = e.target.getAttribute('data-type');
    const alertContainer = document.getElementById('auth-alert-container');
    const email = document.getElementById('auth-email').value;
    const password = document.getElementById('auth-password').value;
    
    if (formType === 'login') {
        try {
            const data = await apiRequest('POST', '/api/v1/auth/login', { email, password });
            state.user = {
                userId: data.data.userId,
                role: data.data.role
            };
            localStorage.setItem('user', JSON.stringify(state.user));
            
            const isAdmin = state.user && (state.user.role === 'ROLE_ADMIN' || state.user.role === 'ROLE_SUPER_ADMIN');
            if (isAdmin) {
                window.location.href = '/admin-dashboard';
            } else {
                window.location.href = '/';
            }
        } catch (err) {
            alertContainer.innerHTML = `<div class="alert alert-danger" style="display: block;">${err.message}</div>`;
        }
    } else {
        const code = document.getElementById('auth-code').value;
        const name = document.getElementById('auth-name').value;
        
        try {
            await apiRequest('POST', '/api/v1/auth/signup', {
                email,
                verificationCode: code,
                password,
                displayName: name
            });
            alertContainer.innerHTML = `<div class="alert alert-success" style="display: block;">회원가입이 완료되었습니다! 로그인해 주시기 바랍니다.</div>`;
            setTimeout(() => window.location.href = '/login', 1500);
        } catch (err) {
            alertContainer.innerHTML = `<div class="alert alert-danger" style="display: block;">${err.message}</div>`;
        }
    }
};

window.handleAdminLogin = async function(e) {
    e.preventDefault();
    const alertContainer = document.getElementById('admin-alert-container');
    const email = document.getElementById('admin-email').value;
    const password = document.getElementById('admin-password').value;
    
    try {
        const data = await apiRequest('POST', '/api/v1/auth/login', { email, password });
        state.user = {
            userId: data.data.userId,
            role: data.data.role
        };
        localStorage.setItem('user', JSON.stringify(state.user));
        
        const isAdmin = state.user && (state.user.role === 'ROLE_ADMIN' || state.user.role === 'ROLE_SUPER_ADMIN');
        if (isAdmin) {
            window.location.href = '/admin-dashboard';
        } else {
            logout();
            alertContainer.innerHTML = `<div class="alert alert-danger" style="display: block;">관리자 권한이 없는 계정입니다.</div>`;
        }
    } catch (err) {
        alertContainer.innerHTML = `<div class="alert alert-danger" style="display: block;">${err.message}</div>`;
    }
};

window.handleCreateInvitation = async function(e) {
    e.preventDefault();
    const alertContainer = document.getElementById('invitation-alert-container');
    const email = document.getElementById('invite-email').value;
    const role = document.getElementById('invite-role').value;
    
    try {
        const res = await apiRequest('POST', '/api/v1/admin/invitations', { inviteeEmail: email, role });
        alertContainer.innerHTML = `<div class="alert alert-success" style="display: block;">관리자 초대가 성공적으로 완료되었습니다! 웹 로그 콘솔을 확인하여 토큰값을 얻어 가입에 적용하십시오.</div>`;
    } catch (err) {
        alertContainer.innerHTML = `<div class="alert alert-danger" style="display: block;">${err.message}</div>`;
    }
};

window.handleBreachSubmit = async function(e) {
    e.preventDefault();
    const alertContainer = document.getElementById('dashboard-alert-container');
    const reason = document.getElementById('breach-reason').value;
    const details = document.getElementById('breach-details').value;
    
    try {
        const res = await apiRequest('POST', '/api/v1/admin/breach-notification', { incidentTitle: reason, incidentDetails: details });
        alertContainer.innerHTML = `<div class="alert alert-success" style="display: block;">비상 알림 전송이 시작되었습니다. 총 ${res.data.notified}명의 사용자에게 통보되었습니다.</div>`;
    } catch (e) {
        alertContainer.innerHTML = `<div class="alert alert-danger" style="display: block;">알림 전송 실패: ${e.message}</div>`;
    }
};

window.handleApproveUser = async function(userId) {
    const alertContainer = document.getElementById('dashboard-alert-container');
    try {
        await apiRequest('PATCH', `/api/v1/admin/users/${userId}/approve`);
        alertContainer.innerHTML = `<div class="alert alert-success" style="display: block;">사용자 ${userId} 가 성공적으로 승인되었습니다.</div>`;
        loadPendingUsers();
    } catch (e) {
        alertContainer.innerHTML = `<div class="alert alert-danger" style="display: block;">승인 처리 실패: ${e.message} (최고 관리자 권한이 필요합니다.)</div>`;
    }
};

async function loadPendingUsers() {
    const container = document.getElementById('pending-users-list');
    if (!container) return;
    try {
        const res = await apiRequest('GET', '/api/v1/admin/users/pending');
        const users = res.data || [];
        
        if (users.length === 0) {
            container.innerHTML = `<div style="text-align: center; padding: 2rem; color: var(--text-muted);">대기 중인 신규 가입 승인 건이 없습니다.</div>`;
            return;
        }
        
        container.innerHTML = users.map(u => `
            <div style="display: flex; justify-content: space-between; align-items: center; padding: 0.8rem 0; border-bottom: 1px solid var(--glass-border);">
                <div>
                    <strong>${u.displayName}</strong> (${u.email})
                    <div style="font-size:0.75rem; color: var(--text-muted);">ID: ${u.id} | 역할: ${u.role}</div>
                </div>
                <button class="btn btn-secondary" style="font-size: 0.75rem; padding: 0.3rem 0.6rem;" data-action="approve-user" data-user-id="${u.id}">승인</button>
            </div>
        `).join('');
    } catch (e) {
        container.innerHTML = `<div style="color: var(--danger); padding: 1rem;">목록 조회 실패: ${e.message}</div>`;
    }
}

// ── Initialization ────────────────────────────────────────────────────────
document.addEventListener('DOMContentLoaded', () => {
    initTheme();
    updateAuthUI();
    
    // Auto load data
    if (document.getElementById('pending-users-list')) {
        loadPendingUsers();
    }
    
    // Global event delegation
    document.body.addEventListener('click', (e) => {
        const actionBtn = e.target.closest('[data-action]');
        if (actionBtn) {
            const action = actionBtn.getAttribute('data-action');
            if (action === 'toggle-theme') toggleTheme();
            else if (action === 'logout') logout();
            else if (action === 'switch-auth-tab') switchAuthTab(actionBtn.getAttribute('data-tab'));
            else if (action === 'request-verification-code') requestVerificationCode();
            else if (action === 'approve-user') handleApproveUser(actionBtn.getAttribute('data-user-id'));
        }
    });
    
    // Form submissions
    const authForm = document.getElementById('auth-form');
    if (authForm) authForm.addEventListener('submit', handleAuthSubmit);
    
    const adminLoginForm = document.getElementById('admin-login-form');
    if (adminLoginForm) adminLoginForm.addEventListener('submit', handleAdminLogin);
    
    const invitationForm = document.getElementById('invitation-form');
    if (invitationForm) invitationForm.addEventListener('submit', handleCreateInvitation);
    
    const breachForm = document.getElementById('breach-form');
    if (breachForm) breachForm.addEventListener('submit', handleBreachSubmit);
});
"""

with open(app_js_path, "w", encoding="utf-8") as f:
    f.write(content)
