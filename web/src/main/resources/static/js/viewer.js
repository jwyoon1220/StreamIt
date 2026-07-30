const CHZZK_ID = document.querySelector('main[data-chzzk-id]')?.dataset.chzzkId || '';

let allowedSongs = [];
let queueData = [];

const statusLabels = {
    PENDING:  { text: '대기중',    color: '#6366f1' },
    APPROVED: { text: '승인됨',    color: '#10b981' },
    PLAYING:  { text: '재생중 🎵', color: '#f59e0b' },
    PLAYED:   { text: '완료',      color: '#6b7280' },
    REJECTED: { text: '거절됨',    color: '#ef4444' }
};

async function init() {
    await Promise.all([checkSession(), loadAllowedSongs(), loadQueue()]);
    connectWebSocket();
}

async function checkSession() {
    try {
        const res = await fetch('/api/v1/songbook/' + CHZZK_ID + '/session');
        const d = await res.json();
        const active = d.data?.active || false;
        const banner = document.getElementById('session-banner');
        const badge  = document.getElementById('session-badge');
        banner.style.display = 'block';
        if (active) {
            badge.style.background = 'rgba(16,185,129,0.15)';
            badge.style.color = '#10b981';
            badge.innerHTML = '<span style="width:8px;height:8px;border-radius:50%;background:#10b981;display:inline-block;margin-right:6px;"></span>신청 받는 중';
        } else {
            badge.style.background = 'rgba(107,114,128,0.15)';
            badge.style.color = '#6b7280';
            badge.textContent = '신청 마감';
        }
        document.getElementById('allowed-songs-wrap').style.display = active ? 'block' : 'none';
        document.getElementById('session-closed').style.display = active ? 'none' : 'block';
    } catch (e) { console.error(e); }
}

async function loadAllowedSongs() {
    try {
        const res = await fetch('/api/v1/songbook/' + CHZZK_ID + '/allowed-songs');
        const d = await res.json();
        allowedSongs = d.data || [];
        renderAllowedSongs();
    } catch (e) {
        document.getElementById('allowed-loading').textContent = '불러오기 실패';
    }
}

async function loadQueue() {
    try {
        const res = await fetch('/api/v1/songbook/' + CHZZK_ID + '/queue');
        const d = await res.json();
        queueData = d.data || [];
        renderQueue();
        updateAllowedSongsState();
    } catch (e) {
        document.getElementById('queue-loading').textContent = '불러오기 실패';
    }
}

function activeQueueIds() {
    return new Set(queueData.filter(s => ['PENDING','APPROVED','PLAYING'].includes(s.status)).map(s => s.allowedSongId).filter(Boolean));
}

function renderAllowedSongs() {
    const loading = document.getElementById('allowed-loading');
    const empty   = document.getElementById('allowed-empty');
    const list    = document.getElementById('allowed-list');

    loading.style.display = 'none';
    list.querySelectorAll('.allowed-item').forEach(el => el.remove());

    if (allowedSongs.length === 0) { empty.style.display = 'block'; return; }
    empty.style.display = 'none';

    list.style.cssText = 'display:grid;grid-template-columns:repeat(2,1fr);gap:1rem;align-items:start;';

    const inQueue = activeQueueIds();
    allowedSongs.forEach(song => list.appendChild(createAllowedCard(song, inQueue.has(song.id))));
}

function updateAllowedSongsState() {
    const inQueue = activeQueueIds();
    document.querySelectorAll('.allowed-item').forEach(card => {
        const id = card.dataset.id;
        const btn = card.querySelector('.request-btn');
        if (!btn) return;
        const inQ = inQueue.has(id);
        btn.disabled = inQ;
        btn.textContent = inQ ? '신청됨' : '신청';
        btn.style.background = inQ ? 'var(--bg-secondary)' : 'var(--primary)';
        btn.style.color = inQ ? 'var(--text-muted)' : '#fff';
    });
}

function createAllowedCard(song, alreadyInQueue) {
    const div = document.createElement('div');
    div.className = 'glass-card allowed-item';
    div.dataset.id = song.id;
    div.style.cssText = 'border-radius:14px;overflow:hidden;display:flex;flex-direction:column;';

    const cover = song.coverUrl
        ? '<img src="' + escHtml(song.coverUrl) + '" alt="" style="width:100%;aspect-ratio:1/1;object-fit:cover;display:block;flex-shrink:0;">'
        : '<div style="width:100%;aspect-ratio:1/1;background:var(--bg-secondary);flex-shrink:0;display:flex;align-items:center;justify-content:center;font-size:2.8rem;">🎵</div>';

    div.innerHTML = cover +
        '<div style="padding:0.65rem 0.75rem 0.5rem;flex:1;display:flex;flex-direction:column;gap:0.2rem;">' +
            '<div style="font-weight:700;font-size:0.85rem;overflow:hidden;text-overflow:ellipsis;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;line-height:1.35;word-break:break-all;">' + escHtml(song.title) + '</div>' +
            '<div style="font-size:0.73rem;color:var(--text-muted);overflow:hidden;text-overflow:ellipsis;display:-webkit-box;-webkit-line-clamp:1;-webkit-box-orient:vertical;">' + escHtml(song.artist || '') + (song.album ? ' · ' + escHtml(song.album) : '') + '</div>' +
        '</div>' +
        '<div style="padding:0 0.8rem 0.8rem;">' +
            '<button class="request-btn" ' +
                'style="width:100%;padding:0.42rem 0;border-radius:10px;border:none;cursor:pointer;font-size:0.83rem;font-weight:600;' +
                'background:' + (alreadyInQueue ? 'var(--bg-secondary)' : 'var(--primary)') + ';' +
                'color:' + (alreadyInQueue ? 'var(--text-muted)' : '#fff') + ';"' +
                (alreadyInQueue ? ' disabled' : '') + '>' +
                (alreadyInQueue ? '신청됨' : '신청') +
            '</button>' +
        '</div>';

    div.querySelector('.request-btn').addEventListener('click', () => requestSong(song.id));
    return div;
}

async function requestSong(allowedSongId) {
    try {
        const res = await apiRequest('POST', '/api/v1/songbook/' + CHZZK_ID + '/request', { allowedSongId });
        if (res?.data) {
            queueData.push(res.data);
            renderQueue();
            updateAllowedSongsState();
            Toast.show('신청이 완료되었습니다!', 'success');
        }
    } catch (err) {
        Toast.show(err.message, 'danger');
    }
}

function renderQueue() {
    const loading = document.getElementById('queue-loading');
    const empty   = document.getElementById('queue-empty');
    const list    = document.getElementById('queue-list');

    loading.style.display = 'none';
    list.querySelectorAll('.queue-item').forEach(el => el.remove());

    const active = queueData.filter(s => ['PENDING','APPROVED','PLAYING'].includes(s.status));
    active.sort((a, b) => a.position - b.position || a.createdAt.localeCompare(b.createdAt));

    if (active.length === 0) { empty.style.display = 'block'; return; }
    empty.style.display = 'none';
    active.forEach(song => list.appendChild(createQueueCard(song)));
}

function createQueueCard(song) {
    const st = statusLabels[song.status] || { text: song.status, color: '#6366f1' };
    const div = document.createElement('div');
    div.className = 'glass-card queue-item';
    div.dataset.id = song.id;
    div.style.cssText = 'padding:0.85rem 1rem;border-radius:12px;display:flex;align-items:center;gap:0.85rem;';

    const cover = song.coverUrl
        ? '<img src="' + escHtml(song.coverUrl) + '" alt="" width="44" height="44" style="border-radius:6px;object-fit:cover;flex-shrink:0;">'
        : '<div style="width:44px;height:44px;border-radius:6px;background:var(--bg-secondary);flex-shrink:0;display:flex;align-items:center;justify-content:center;font-size:1.2rem;">🎵</div>';

    div.innerHTML = cover +
        '<div style="flex:1;min-width:0;">' +
            '<div style="font-weight:600;font-size:0.88rem;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">' + escHtml(song.title) + '</div>' +
            '<div style="font-size:0.76rem;color:var(--text-muted);">' + escHtml(song.artist || '') + '</div>' +
        '</div>' +
        '<span style="background:' + st.color + '20;color:' + st.color + ';padding:0.2rem 0.5rem;border-radius:12px;font-size:0.72rem;font-weight:600;white-space:nowrap;">' + st.text + '</span>';
    return div;
}

function connectWebSocket() {
    const proto = location.protocol === 'https:' ? 'wss:' : 'ws:';
    const ws = new WebSocket(proto + '//' + location.host + '/ws/songbook?chzzkId=' + CHZZK_ID);
    ws.addEventListener('message', e => {
        try {
            const msg = JSON.parse(e.data);
            if (msg.event === 'QUEUE_UPDATE') {
                const idx = queueData.findIndex(s => s.id === msg.song.id);
                if (idx >= 0) queueData[idx] = msg.song; else queueData.push(msg.song);
                renderQueue();
                updateAllowedSongsState();
            } else if (msg.event === 'SONG_DELETED') {
                queueData = queueData.filter(s => s.id !== msg.songId);
                renderQueue();
                updateAllowedSongsState();
            } else if (msg.event === 'SESSION_STARTED' || msg.event === 'SESSION_STOPPED') {
                checkSession();
            } else if (msg.event === 'ALLOWED_SONGS_UPDATED') {
                loadAllowedSongs();
            }
        } catch (err) { console.warn('WS parse error', err); }
    });
    ws.addEventListener('close', () => setTimeout(connectWebSocket, 3000));
}

function escHtml(s) {
    return String(s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

init();
