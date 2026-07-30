// ── Form Create Page ───────────────────────────────────────────────────────
let fields = [];
let fieldIdCounter = 0;

document.addEventListener('DOMContentLoaded', () => {
    if (!state.user) {
        document.getElementById('form-unauth').style.display = 'block';
        return;
    }
    document.getElementById('form-create-content').style.display = 'block';

    document.getElementById('add-field-btn').addEventListener('click', addField);
    document.getElementById('create-form-btn').addEventListener('click', handleCreate);
    document.getElementById('copy-url-btn')?.addEventListener('click', () => {
        const url = document.getElementById('share-url').textContent;
        navigator.clipboard.writeText(url).then(() => Toast.show('링크가 복사됐습니다!', 'success'));
    });
});

function addField() {
    const localId = ++fieldIdCounter;
    fields.push({ localId, type: 'SHORT_TEXT', label: '', required: false, options: [] });
    renderFields();
    const last = document.querySelector(`[data-local-id="${localId}"] .field-label-input`);
    if (last) last.focus();
}

function removeField(localId) {
    fields = fields.filter(f => f.localId !== localId);
    renderFields();
}

function renderFields() {
    const container = document.getElementById('fields-container');
    const emptyMsg = document.getElementById('fields-empty');
    container.innerHTML = '';
    emptyMsg.style.display = fields.length === 0 ? 'block' : 'none';

    fields.forEach((field, idx) => {
        const isChoice = field.type === 'SINGLE_CHOICE' || field.type === 'MULTIPLE_CHOICE';
        const div = document.createElement('div');
        div.dataset.localId = field.localId;
        div.style.cssText = 'border:1px solid rgba(255,255,255,0.1);border-radius:12px;padding:1.1rem;margin-bottom:0.85rem;background:rgba(255,255,255,0.03);';
        div.innerHTML = `
            <div style="display:flex;align-items:center;gap:0.5rem;margin-bottom:0.75rem;flex-wrap:wrap;">
                <span style="font-size:0.78rem;color:var(--text-muted);min-width:2rem;">${idx + 1}.</span>
                <input type="text" class="form-input field-label-input" placeholder="질문 내용" maxlength="200"
                    value="${escHtml(field.label)}" style="flex:1;font-size:0.88rem;">
                <select class="form-input field-type-select" style="width:auto;font-size:0.82rem;padding:0.4rem 0.6rem;">
                    <option value="SHORT_TEXT" ${field.type==='SHORT_TEXT'?'selected':''}>단답형</option>
                    <option value="LONG_TEXT" ${field.type==='LONG_TEXT'?'selected':''}>장문형</option>
                    <option value="SINGLE_CHOICE" ${field.type==='SINGLE_CHOICE'?'selected':''}>단일 선택</option>
                    <option value="MULTIPLE_CHOICE" ${field.type==='MULTIPLE_CHOICE'?'selected':''}>다중 선택</option>
                </select>
                <label style="display:flex;align-items:center;gap:0.3rem;font-size:0.82rem;cursor:pointer;white-space:nowrap;">
                    <input type="checkbox" class="field-required-chk" ${field.required?'checked':''}> 필수
                </label>
                <button type="button" class="field-remove-btn" style="padding:0.3rem 0.55rem;border-radius:6px;background:rgba(239,68,68,0.12);color:#f87171;border:none;cursor:pointer;font-size:0.8rem;">✕</button>
            </div>
            <div class="field-options-area" style="display:${isChoice?'block':'none'};">
                <label style="font-size:0.8rem;color:var(--text-muted);display:block;margin-bottom:0.3rem;">선택지 (한 줄에 하나씩)</label>
                <textarea class="form-input field-options-ta" rows="3" style="font-size:0.83rem;resize:vertical;" placeholder="선택지1&#10;선택지2&#10;선택지3">${(field.options||[]).join('\n')}</textarea>
            </div>
        `;

        div.querySelector('.field-label-input').addEventListener('input', e => {
            const f = fields.find(f => f.localId === field.localId);
            if (f) f.label = e.target.value;
        });
        div.querySelector('.field-type-select').addEventListener('change', e => {
            const f = fields.find(f => f.localId === field.localId);
            if (f) { f.type = e.target.value; renderFields(); }
        });
        div.querySelector('.field-required-chk').addEventListener('change', e => {
            const f = fields.find(f => f.localId === field.localId);
            if (f) f.required = e.target.checked;
        });
        div.querySelector('.field-options-ta')?.addEventListener('input', e => {
            const f = fields.find(f => f.localId === field.localId);
            if (f) f.options = e.target.value.split('\n').map(s => s.trim()).filter(Boolean);
        });
        div.querySelector('.field-remove-btn').addEventListener('click', () => removeField(field.localId));

        container.appendChild(div);
    });
}

async function handleCreate() {
    const alertContainer = 'create-alert-container';
    clearAlert(alertContainer);

    const title = document.getElementById('form-title').value.trim();
    const description = document.getElementById('form-description').value.trim();
    const license = document.getElementById('form-license').value;
    const collectNickname = document.getElementById('collect-nickname').checked;
    const collectEmail = document.getElementById('collect-email').checked;

    if (!title) { showAlert(alertContainer, '제목을 입력해 주세요.', 'danger'); return; }
    if (!license) { showAlert(alertContainer, '라이선스를 선택해 주세요.', 'danger'); return; }

    for (let i = 0; i < fields.length; i++) {
        const f = fields[i];
        if (!f.label.trim()) { showAlert(alertContainer, `${i+1}번 질문에 내용을 입력해 주세요.`, 'danger'); return; }
        if ((f.type === 'SINGLE_CHOICE' || f.type === 'MULTIPLE_CHOICE') && f.options.length === 0) {
            showAlert(alertContainer, `${i+1}번 선택형 질문에 선택지를 입력해 주세요.`, 'danger'); return;
        }
    }

    const body = {
        title,
        description: description || null,
        license,
        collectNickname,
        collectEmail,
        fields: fields.map((f, idx) => ({
            label: f.label.trim(),
            type: f.type,
            required: f.required,
            options: (f.type === 'SINGLE_CHOICE' || f.type === 'MULTIPLE_CHOICE') ? f.options : null
        }))
    };

    const btn = document.getElementById('create-form-btn');
    setButtonLoading(btn, true, '생성 중...');
    try {
        const res = await apiRequest('POST', '/api/v1/forms', body);
        const newFormId = res.data.form.id;
        const shareUrl = `${window.location.origin}/form?id=${newFormId}`;
        document.getElementById('share-url').textContent = shareUrl;
        document.getElementById('form-create-content').querySelector('form')?.reset?.();
        document.getElementById('create-form-btn').style.display = 'none';
        document.getElementById('create-success-panel').style.display = 'block';
        document.getElementById('create-success-panel').scrollIntoView({ behavior: 'smooth' });
    } catch (err) {
        showAlert(alertContainer, err.message, 'danger');
    } finally {
        setButtonLoading(btn, false, '폼 생성하기');
    }
}

function escHtml(str) {
    if (!str) return '';
    return str.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}
