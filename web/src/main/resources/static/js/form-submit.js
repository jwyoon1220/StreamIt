// ── Form Submit Page ───────────────────────────────────────────────────────
const LICENSE_LABELS = {
    CC0: 'CC0 — 퍼블릭 도메인',
    CC_BY: 'CC BY — 저작자표시',
    CC_BY_SA: 'CC BY-SA — 저작자표시-동일조건',
    CC_BY_NC: 'CC BY-NC — 저작자표시-비영리',
    CC_BY_NC_SA: 'CC BY-NC-SA — 저작자표시-비영리-동일조건',
    CC_BY_ND: 'CC BY-ND — 저작자표시-변경금지',
    CC_BY_NC_ND: 'CC BY-NC-ND — 저작자표시-비영리-변경금지'
};

document.addEventListener('DOMContentLoaded', () => {
    const mainEl = document.querySelector('[data-form-id]');
    const formId = mainEl ? mainEl.dataset.formId : '';

    if (!formId) {
        document.getElementById('form-not-found').style.display = 'block';
        return;
    }
    loadForm(formId);
});

async function loadForm(formId) {
    try {
        const res = await fetch(`/api/v1/forms/${formId}`);
        if (!res.ok) {
            document.getElementById('form-not-found').style.display = 'block';
            return;
        }
        const data = (await res.json()).data;
        renderForm(formId, data);
    } catch {
        document.getElementById('form-not-found').style.display = 'block';
    }
}

function renderForm(formId, data) {
    const { form, fields } = data;

    document.getElementById('form-title').textContent = form.title;
    const descEl = document.getElementById('form-description');
    if (form.description) {
        descEl.textContent = form.description;
    } else {
        descEl.style.display = 'none';
    }
    document.getElementById('form-license').textContent = LICENSE_LABELS[form.license] || form.license;

    if (form.isClosed) {
        document.getElementById('form-closed-banner').style.display = 'block';
        document.getElementById('form-submit-btn').disabled = true;
    }

    if (form.collectNickname) document.getElementById('nickname-group').style.display = 'block';
    if (form.collectEmail) document.getElementById('email-group').style.display = 'block';

    renderFields(fields);
    document.getElementById('form-content').style.display = 'block';

    document.getElementById('form-submit-form').addEventListener('submit', e => {
        e.preventDefault();
        handleSubmit(formId, fields, form);
    });
}

function renderFields(fields) {
    const container = document.getElementById('form-fields-container');
    container.innerHTML = '';
    fields.forEach((field, idx) => {
        const wrapper = document.createElement('div');
        wrapper.style.cssText = 'margin-bottom:1.5rem;';
        wrapper.dataset.fieldId = field.id;

        const label = document.createElement('label');
        label.className = 'form-label';
        label.htmlFor = `field-${idx}`;
        label.innerHTML = escHtml(field.label) + (field.required ? ' <span style="color:#f87171;">*</span>' : ' <span style="color:var(--text-muted);font-size:0.8rem;font-weight:400;">(선택)</span>');
        wrapper.appendChild(label);

        if (field.type === 'SHORT_TEXT') {
            const input = document.createElement('input');
            input.type = 'text';
            input.id = `field-${idx}`;
            input.className = 'form-input';
            input.maxLength = 500;
            input.dataset.fieldId = field.id;
            wrapper.appendChild(input);
        } else if (field.type === 'LONG_TEXT') {
            const ta = document.createElement('textarea');
            ta.id = `field-${idx}`;
            ta.className = 'form-input';
            ta.rows = 4;
            ta.maxLength = 5000;
            ta.style.resize = 'vertical';
            ta.dataset.fieldId = field.id;
            wrapper.appendChild(ta);
        } else if (field.type === 'SINGLE_CHOICE') {
            const optDiv = document.createElement('div');
            optDiv.style.cssText = 'display:flex;flex-direction:column;gap:0.5rem;margin-top:0.35rem;';
            (field.options || []).forEach(opt => {
                const lbl = document.createElement('label');
                lbl.style.cssText = 'display:flex;align-items:center;gap:0.55rem;cursor:pointer;font-size:0.9rem;';
                lbl.innerHTML = `<input type="radio" name="field-${idx}" value="${escHtml(opt)}" data-field-id="${escHtml(field.id)}"> ${escHtml(opt)}`;
                optDiv.appendChild(lbl);
            });
            wrapper.appendChild(optDiv);
        } else if (field.type === 'MULTIPLE_CHOICE') {
            const optDiv = document.createElement('div');
            optDiv.style.cssText = 'display:flex;flex-direction:column;gap:0.5rem;margin-top:0.35rem;';
            (field.options || []).forEach(opt => {
                const lbl = document.createElement('label');
                lbl.style.cssText = 'display:flex;align-items:center;gap:0.55rem;cursor:pointer;font-size:0.9rem;';
                lbl.innerHTML = `<input type="checkbox" value="${escHtml(opt)}" data-field-id="${escHtml(field.id)}" data-multi="true"> ${escHtml(opt)}`;
                optDiv.appendChild(lbl);
            });
            wrapper.appendChild(optDiv);
        }

        container.appendChild(wrapper);
    });
}

function collectAnswers(fields) {
    const answers = [];
    for (const field of fields) {
        if (field.type === 'SHORT_TEXT' || field.type === 'LONG_TEXT') {
            const el = document.querySelector(`input[data-field-id="${field.id}"], textarea[data-field-id="${field.id}"]`);
            answers.push({ fieldId: field.id, answer: el ? el.value.trim() : '' });
        } else if (field.type === 'SINGLE_CHOICE') {
            const checked = document.querySelector(`input[type="radio"][data-field-id="${field.id}"]:checked`);
            answers.push({ fieldId: field.id, answer: checked ? checked.value : '' });
        } else if (field.type === 'MULTIPLE_CHOICE') {
            const checked = [...document.querySelectorAll(`input[type="checkbox"][data-field-id="${field.id}"]:checked`)].map(el => el.value);
            answers.push({ fieldId: field.id, answer: JSON.stringify(checked) });
        }
    }
    return answers;
}

async function handleSubmit(formId, fields, form) {
    const alertContainer = 'form-alert-container';
    clearAlert(alertContainer);
    const btn = document.getElementById('form-submit-btn');

    const answers = collectAnswers(fields);

    for (const field of fields) {
        if (!field.required) continue;
        const ans = answers.find(a => a.fieldId === field.id);
        if (!ans || !ans.answer || ans.answer === '[]') {
            showAlert(alertContainer, `'${field.label}' 필드는 필수입니다.`, 'danger');
            return;
        }
    }

    const body = {
        answers,
        nickname: form.collectNickname ? (document.getElementById('submit-nickname')?.value.trim() || null) : null,
        email: form.collectEmail ? (document.getElementById('submit-email')?.value.trim() || null) : null
    };

    setButtonLoading(btn, true, '제출 중...');
    try {
        await apiRequest('POST', `/api/v1/forms/${formId}/submit`, body);
        document.getElementById('form-submit-form').style.display = 'none';
        document.getElementById('form-success').style.display = 'block';
    } catch (err) {
        showAlert(alertContainer, err.message, 'danger');
    } finally {
        setButtonLoading(btn, false, '제출하기');
    }
}

function escHtml(str) {
    if (!str) return '';
    return str.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}
