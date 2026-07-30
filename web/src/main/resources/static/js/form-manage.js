// ── Form Manage Page ───────────────────────────────────────────────────────
const LICENSE_LABELS_MANAGE = {
    CC0: 'CC0', CC_BY: 'CC BY', CC_BY_SA: 'CC BY-SA',
    CC_BY_NC: 'CC BY-NC', CC_BY_NC_SA: 'CC BY-NC-SA',
    CC_BY_ND: 'CC BY-ND', CC_BY_NC_ND: 'CC BY-NC-ND'
};

let cachedForms = [];

document.addEventListener('DOMContentLoaded', () => {
    if (!state.user) {
        document.getElementById('form-manage-unauth').style.display = 'block';
        return;
    }
    document.getElementById('form-manage-content').style.display = 'block';
    loadForms();

    document.getElementById('back-to-list-btn').addEventListener('click', showFormsList);
});

async function loadForms() {
    try {
        const res = await apiRequest('GET', '/api/v1/forms');
        cachedForms = res.data || [];
        renderForms(cachedForms);
    } catch (err) {
        Toast.show(err.message, 'danger');
    }
}

function renderForms(forms) {
    const listEl = document.getElementById('forms-list');
    const emptyEl = document.getElementById('forms-empty');
    listEl.innerHTML = '';

    if (forms.length === 0) {
        emptyEl.style.display = 'block';
        return;
    }
    emptyEl.style.display = 'none';

    forms.forEach(form => {
        const card = document.createElement('div');
        card.className = 'glass-card';
        card.style.cssText = 'padding:1.25rem 1.4rem;border-radius:16px;margin-bottom:1rem;';

        const closedBadge = form.isClosed
            ? `<span style="padding:0.2rem 0.6rem;border-radius:20px;background:rgba(239,68,68,0.15);color:#f87171;font-size:0.75rem;font-weight:600;">마감</span>`
            : `<span style="padding:0.2rem 0.6rem;border-radius:20px;background:rgba(16,185,129,0.15);color:#34d399;font-size:0.75rem;font-weight:600;">접수 중</span>`;

        const licenseBadge = `<span style="padding:0.15rem 0.5rem;border-radius:20px;background:rgba(99,102,241,0.12);color:var(--primary-light);font-size:0.75rem;">${LICENSE_LABELS_MANAGE[form.license] || form.license}</span>`;

        card.innerHTML = `
            <div style="display:flex;align-items:flex-start;justify-content:space-between;gap:1rem;flex-wrap:wrap;">
                <div style="flex:1;min-width:0;">
                    <div style="display:flex;align-items:center;gap:0.5rem;margin-bottom:0.35rem;flex-wrap:wrap;">
                        ${closedBadge}
                        ${licenseBadge}
                    </div>
                    <h3 style="font-size:1rem;font-weight:700;margin-bottom:0.2rem;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${escHtml(form.title)}</h3>
                    <p style="font-size:0.8rem;color:var(--text-muted);">응답 ${form.submissionCount}개 · ${new Date(form.createdAt).toLocaleDateString('ko-KR')}</p>
                </div>
                <div style="display:flex;gap:0.5rem;flex-shrink:0;flex-wrap:wrap;align-items:center;">
                    <button class="btn-view-subs" data-id="${form.id}" data-title="${escHtml(form.title)}"
                        style="padding:0.4rem 0.75rem;border-radius:8px;background:rgba(99,102,241,0.15);color:var(--primary-light);border:none;cursor:pointer;font-size:0.82rem;font-weight:600;">응답 보기</button>
                    <a href="/form?id=${form.id}" target="_blank"
                        style="padding:0.4rem 0.75rem;border-radius:8px;background:rgba(255,255,255,0.06);color:var(--text-muted);text-decoration:none;font-size:0.82rem;">미리보기</a>
                    <button class="btn-toggle-close" data-id="${form.id}" data-closed="${form.isClosed}"
                        style="padding:0.4rem 0.75rem;border-radius:8px;background:rgba(255,255,255,0.06);border:none;cursor:pointer;font-size:0.82rem;color:var(--text-muted);">${form.isClosed ? '재개' : '마감'}</button>
                    <button class="btn-delete-form" data-id="${form.id}" data-title="${escHtml(form.title)}"
                        style="padding:0.4rem 0.75rem;border-radius:8px;background:rgba(239,68,68,0.1);color:#f87171;border:none;cursor:pointer;font-size:0.82rem;">삭제</button>
                </div>
            </div>
        `;
        listEl.appendChild(card);
    });

    // 이벤트 위임
    listEl.addEventListener('click', handleListClick);
}

function handleListClick(e) {
    const viewBtn = e.target.closest('.btn-view-subs');
    if (viewBtn) { viewSubmissions(viewBtn.dataset.id, viewBtn.dataset.title); return; }

    const toggleBtn = e.target.closest('.btn-toggle-close');
    if (toggleBtn) { toggleClose(toggleBtn.dataset.id, toggleBtn.dataset.closed === 'true'); return; }

    const deleteBtn = e.target.closest('.btn-delete-form');
    if (deleteBtn) { deleteForm(deleteBtn.dataset.id, deleteBtn.dataset.title); return; }
}

async function viewSubmissions(formId, formTitle) {
    document.getElementById('submissions-form-title').textContent = formTitle;
    document.getElementById('csv-download-btn').href = `/api/v1/forms/${formId}/submissions/export`;
    document.getElementById('forms-list-panel').style.display = 'none';
    document.getElementById('submissions-panel').style.display = 'block';
    document.getElementById('submissions-list').innerHTML = '<div class="skeleton-row"></div><div class="skeleton-row"></div>';
    document.getElementById('submissions-empty').style.display = 'none';

    try {
        const [subRes, detailRes] = await Promise.all([
            apiRequest('GET', `/api/v1/forms/${formId}/submissions`),
            fetch(`/api/v1/forms/${formId}`).then(r => r.json())
        ]);
        const submissions = subRes.data || [];
        const formDetail = detailRes.data;
        const fieldMap = Object.fromEntries((formDetail?.fields || []).map(f => [f.id, f.label]));

        document.getElementById('submissions-count').textContent = `총 ${submissions.length}개의 응답`;

        if (submissions.length === 0) {
            document.getElementById('submissions-list').innerHTML = '';
            document.getElementById('submissions-empty').style.display = 'block';
            return;
        }

        document.getElementById('submissions-list').innerHTML = submissions.map(sub => `
            <div class="glass-card" style="padding:1.1rem 1.25rem;border-radius:14px;margin-bottom:0.85rem;">
                <div style="display:flex;align-items:center;gap:0.75rem;margin-bottom:0.75rem;font-size:0.83rem;color:var(--text-muted);">
                    <span style="font-weight:600;color:var(--text);">${sub.nickname ? escHtml(sub.nickname) : '익명'}</span>
                    ${sub.hasEmail ? '<span style="font-size:1rem;" title="이메일 제공">✉</span>' : ''}
                    <span>· ${new Date(sub.submittedAt).toLocaleString('ko-KR')}</span>
                </div>
                <div style="border-top:1px solid rgba(255,255,255,0.06);padding-top:0.75rem;display:flex;flex-direction:column;gap:0.6rem;">
                    ${sub.answers.map(ans => {
                        const label = fieldMap[ans.fieldId] ? escHtml(fieldMap[ans.fieldId]) : escHtml(ans.fieldId);
                        let answerText = ans.answer;
                        try {
                            const parsed = JSON.parse(ans.answer);
                            if (Array.isArray(parsed)) answerText = parsed.map(escHtml).join(', ');
                        } catch {}
                        return `<div><p style="font-size:0.78rem;color:var(--text-muted);margin-bottom:0.15rem;">${label}</p><p style="font-size:0.88rem;">${escHtml(answerText)}</p></div>`;
                    }).join('')}
                </div>
            </div>
        `).join('');
    } catch (err) {
        Toast.show(err.message, 'danger');
    }
}

function showFormsList() {
    document.getElementById('submissions-panel').style.display = 'none';
    document.getElementById('forms-list-panel').style.display = 'block';
}

async function toggleClose(formId, isClosed) {
    try {
        await apiRequest('PATCH', `/api/v1/forms/${formId}/status`, { isClosed: !isClosed });
        Toast.show(isClosed ? '폼이 재개되었습니다.' : '폼이 마감되었습니다.', 'success');
        await loadForms();
    } catch (err) {
        Toast.show(err.message, 'danger');
    }
}

async function deleteForm(formId, title) {
    if (!confirm(`"${title}" 폼을 삭제하시겠습니까?\n모든 응답이 함께 삭제됩니다.`)) return;
    try {
        await apiRequest('DELETE', `/api/v1/forms/${formId}`);
        Toast.show('폼이 삭제되었습니다.', 'success');
        await loadForms();
    } catch (err) {
        Toast.show(err.message, 'danger');
    }
}

function escHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}
