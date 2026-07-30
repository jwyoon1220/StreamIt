let sessionActive = false;
let chzzkId = '';
let queueData = [];
let allowedSongs = [];

const statusLabels = {
    PENDING:  { text: '대기중',    color: '#6366f1', next: ['PLAYING','REJECTED'] },
    APPROVED: { text: '승인됨',    color: '#10b981', next: ['PLAYING','REJECTED'] },
    PLAYING:  { text: '재생중 🎵', color: '#f59e0b', next: ['PLAYED'] },
    PLAYED:   { text: '완료',      color: '#6b7280', next: [] },
    REJECTED: { text: '거절됨',    color: '#ef4444', next: [] }
};

async function init() {
    const user = JSON.parse(localStorage.getItem('user'));
    if (!user || user.role !== 'ROLE_STREAMER') {
        document.getElementById('manage-unauth').style.display = 'block';
        return;
    }
    document.getElementById('manage-content').style.display = 'block';

    chzzkId = localStorage.getItem('chzzkId') || '';
    if (chzzkId) {
        document.getElementById('manage-viewer-link').innerHTML =
            '시청자 링크: <a href="/songbook/' + chzzkId + '" target="_blank" style="color:var(--primary);">' +
            location.origin + '/songbook/' + chzzkId + '</a>';
    }

    await Promise.all([loadSessionStatus(), loadAllowedSongs(), loadQueue()]);
    if (chzzkId) connectWebSocket();
}

// ── Session ──────────────────────────────────────────────────────────────────

async function loadSessionStatus() {
    if (!chzzkId) return;
    try {
        const res = await fetch('/api/v1/songbook/' + chzzkId + '/session');
        const d = await res.json();
        sessionActive = d.data?.active || false;
        updateSessionUI();
    } catch (e) { console.error(e); }
}

function updateSessionUI() {
    const ind = document.getElementById('session-indicator');
    const btn = document.getElementById('session-toggle-btn');
    if (sessionActive) {
        ind.textContent = '● 신청 받는 중';
        ind.style.color = '#10b981';
        btn.textContent = '신청 중단하기';
        btn.style.background = '#ef4444';
    } else {
        ind.textContent = '○ 신청 중지됨';
        ind.style.color = '#6b7280';
        btn.textContent = '신청 받기 시작';
        btn.style.background = '';
    }
}

document.getElementById('session-toggle-btn').addEventListener('click', async () => {
    const btn = document.getElementById('session-toggle-btn');
    btn.disabled = true;
    try {
        const action = sessionActive ? 'stop' : 'start';
        await apiRequest('POST', '/api/v1/songbook/session/' + action);
        sessionActive = !sessionActive;
        updateSessionUI();
        Toast.show(sessionActive ? '신청 받기를 시작했습니다' : '신청을 중단했습니다', 'success');
    } catch (err) {
        Toast.show(err.message, 'danger');
    } finally {
        btn.disabled = false;
    }
});

// ── Allowed Songs ─────────────────────────────────────────────────────────────

async function loadAllowedSongs() {
    if (!chzzkId) return;
    try {
        const res = await fetch('/api/v1/songbook/' + chzzkId + '/allowed-songs');
        const d = await res.json();
        allowedSongs = d.data || [];
        renderAllowedSongs();
    } catch (e) { console.error(e); }
}

function renderAllowedSongs() {
    const list = document.getElementById('allowed-songs-list');
    const empty = document.getElementById('allowed-songs-empty');
    list.querySelectorAll('.allowed-manage-item').forEach(el => el.remove());

    document.getElementById('allowed-count').textContent = allowedSongs.length + '곡';

    if (allowedSongs.length === 0) { empty.style.display = 'block'; return; }
    empty.style.display = 'none';

    allowedSongs.forEach(song => {
        const div = document.createElement('div');
        div.className = 'glass-card allowed-manage-item';
        div.style.cssText = 'padding:0.7rem 0.85rem;border-radius:10px;display:flex;align-items:center;gap:0.75rem;';

        const cover = song.coverUrl
            ? '<img src="' + escHtml(song.coverUrl) + '" alt="" width="40" height="40" style="border-radius:5px;object-fit:cover;flex-shrink:0;">'
            : '<div style="width:40px;height:40px;border-radius:5px;background:var(--bg-secondary);flex-shrink:0;display:flex;align-items:center;justify-content:center;font-size:1.1rem;">🎵</div>';

        div.innerHTML = cover +
            '<div style="flex:1;min-width:0;">' +
                '<div style="font-weight:600;font-size:0.85rem;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">' + escHtml(song.title) + '</div>' +
                '<div style="font-size:0.75rem;color:var(--text-muted);">' + escHtml(song.artist || '') + (song.album ? ' · ' + escHtml(song.album) : '') + '</div>' +
            '</div>' +
            '<button class="allowed-delete-btn" data-id="' + escHtml(song.id) + '" ' +
                'style="padding:0.2rem 0.5rem;border-radius:6px;border:1px solid var(--border);background:none;color:#ef4444;cursor:pointer;font-size:0.75rem;flex-shrink:0;">✕ 제거</button>';

        list.appendChild(div);
    });
}

document.getElementById('allowed-songs-list').addEventListener('click', async e => {
    const btn = e.target.closest('.allowed-delete-btn');
    if (!btn) return;
    if (!confirm('이 곡을 허용 목록에서 제거하시겠습니까?')) return;
    const id = btn.dataset.id;
    try {
        await apiRequest('DELETE', '/api/v1/songbook/allowed-songs/' + id);
        allowedSongs = allowedSongs.filter(s => s.id !== id);
        renderAllowedSongs();
        Toast.show('허용 목록에서 제거했습니다', 'success');
    } catch (err) { Toast.show(err.message, 'danger'); }
});

document.getElementById('allowed-spotify-btn').addEventListener('click', searchAllowedSpotify);
document.getElementById('allowed-spotify-input').addEventListener('keydown', e => {
    if (e.key === 'Enter') searchAllowedSpotify();
});

async function searchAllowedSpotify() {
    const q = document.getElementById('allowed-spotify-input').value.trim();
    if (!q) return;
    const btn = document.getElementById('allowed-spotify-btn');
    btn.disabled = true; btn.textContent = '...';
    try {
        const res = await fetch('/api/v1/songbook/search/spotify?q=' + encodeURIComponent(q));
        const d = await res.json();
        renderAllowedSpotifyResults(d.data || []);
    } catch (e) { Toast.show('검색 실패', 'danger'); }
    finally { btn.disabled = false; btn.textContent = '검색'; }
}

function renderAllowedSpotifyResults(tracks) {
    const container = document.getElementById('allowed-spotify-results');
    container.innerHTML = '';
    container.style.display = tracks.length ? 'block' : 'none';
    tracks.forEach(track => {
        const item = document.createElement('div');
        item.style.cssText = 'display:flex;align-items:center;gap:0.65rem;padding:0.55rem 0.75rem;cursor:pointer;border-bottom:1px solid var(--border);';
        item.innerHTML =
            (track.coverUrl ? '<img src="' + escHtml(track.coverUrl) + '" alt="" width="34" height="34" style="border-radius:4px;flex-shrink:0;">' : '') +
            '<div style="flex:1;min-width:0;">' +
                '<div style="font-size:0.83rem;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">' + escHtml(track.name) + '</div>' +
                '<div style="font-size:0.73rem;color:var(--text-muted);">' + escHtml(track.artist) + ' · ' + escHtml(track.album) + '</div>' +
            '</div>' +
            '<button style="padding:0.2rem 0.55rem;border-radius:7px;background:var(--primary);color:#fff;border:none;cursor:pointer;font-size:0.73rem;flex-shrink:0;">추가</button>';
        item.querySelector('button').addEventListener('click', async () => {
            try {
                const res = await apiRequest('POST', '/api/v1/songbook/allowed-songs', {
                    id: track.id, name: track.name, artist: track.artist,
                    album: track.album, externalUrl: track.externalUrl, coverUrl: track.coverUrl
                });
                if (res?.data) {
                    allowedSongs.unshift(res.data);
                    renderAllowedSongs();
                    Toast.show('"' + track.name + '" 추가됨', 'success');
                    container.style.display = 'none';
                    document.getElementById('allowed-spotify-input').value = '';
                }
            } catch (err) { Toast.show(err.message, 'danger'); }
        });
        item.addEventListener('mouseenter', () => item.style.background = 'var(--bg-secondary)');
        item.addEventListener('mouseleave', () => item.style.background = '');
        container.appendChild(item);
    });
}

// ── Queue ─────────────────────────────────────────────────────────────────────

async function loadQueue() {
    try {
        const res = await apiRequest('GET', '/api/v1/songbook/queue');
        queueData = res?.data || [];
        renderQueue();
    } catch (err) {
        document.getElementById('manage-queue-loading').textContent = '불러오기 실패: ' + err.message;
    }
}

function renderQueue() {
    const loading = document.getElementById('manage-queue-loading');
    const empty   = document.getElementById('manage-queue-empty');
    const list    = document.getElementById('manage-queue-list');

    loading.style.display = 'none';
    list.querySelectorAll('.manage-item').forEach(el => el.remove());
    document.getElementById('queue-count').textContent = '총 ' + queueData.length + '곡';

    if (queueData.length === 0) { empty.style.display = 'block'; return; }
    empty.style.display = 'none';
    queueData.forEach((song, idx) => list.appendChild(createManageCard(song, idx)));
}

function createManageCard(song, idx) {
    const st = statusLabels[song.status] || { text: song.status, color: '#6366f1', next: [] };
    const div = document.createElement('div');
    div.className = 'glass-card manage-item';
    div.dataset.id = song.id;
    div.style.cssText = 'padding:0.85rem 1rem;border-radius:12px;display:flex;align-items:center;gap:0.85rem;';

    const nextBtns = st.next.map(s => {
        const labels = { PLAYING: '재생', PLAYED: '완료', REJECTED: '거절', PENDING: '대기' };
        return '<button class="status-btn" data-song="' + escHtml(song.id) + '" data-status="' + s + '" ' +
            'style="padding:0.25rem 0.6rem;border-radius:8px;border:1px solid var(--border);' +
            'background:none;color:var(--text-primary);cursor:pointer;font-size:0.75rem;">' +
            (labels[s] || s) + '</button>';
    }).join('');

    const cover = song.coverUrl
        ? '<img src="' + escHtml(song.coverUrl) + '" alt="" width="44" height="44" style="border-radius:6px;object-fit:cover;flex-shrink:0;">'
        : '<div style="width:44px;height:44px;border-radius:6px;background:var(--bg-secondary);flex-shrink:0;display:flex;align-items:center;justify-content:center;font-size:1.2rem;">🎵</div>';

    div.innerHTML = cover +
        '<div style="flex:1;min-width:0;">' +
            '<div style="font-weight:600;font-size:0.9rem;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">' + escHtml(song.title) + '</div>' +
            '<div style="font-size:0.78rem;color:var(--text-muted);">' + escHtml(song.artist || '') + (song.album ? ' · ' + escHtml(song.album) : '') + '</div>' +
            (song.memo ? '<div style="font-size:0.75rem;color:var(--primary);margin-top:0.15rem;">📝 ' + escHtml(song.memo) + '</div>' : '') +
        '</div>' +
        '<div style="display:flex;flex-direction:column;align-items:flex-end;gap:0.4rem;flex-shrink:0;">' +
            '<span style="background:' + st.color + '20;color:' + st.color + ';padding:0.2rem 0.5rem;border-radius:12px;font-size:0.72rem;font-weight:600;">' + st.text + '</span>' +
            '<div style="display:flex;gap:0.3rem;flex-wrap:wrap;justify-content:flex-end;">' + nextBtns + '</div>' +
            '<div style="display:flex;gap:0.3rem;">' +
                '<button class="move-up-btn" data-idx="' + idx + '" title="위로" style="padding:0.2rem 0.4rem;border-radius:6px;border:1px solid var(--border);background:none;cursor:pointer;font-size:0.75rem;"' + (idx === 0 ? ' disabled' : '') + '>▲</button>' +
                '<button class="move-down-btn" data-idx="' + idx + '" title="아래로" style="padding:0.2rem 0.4rem;border-radius:6px;border:1px solid var(--border);background:none;cursor:pointer;font-size:0.75rem;"' + (idx === queueData.length - 1 ? ' disabled' : '') + '>▼</button>' +
                '<button class="memo-btn" data-song="' + escHtml(song.id) + '" title="메모" style="padding:0.2rem 0.4rem;border-radius:6px;border:1px solid var(--border);background:none;cursor:pointer;font-size:0.75rem;">📝</button>' +
                '<button class="delete-btn" data-song="' + escHtml(song.id) + '" title="삭제" style="padding:0.2rem 0.4rem;border-radius:6px;border:1px solid var(--border);background:none;cursor:pointer;font-size:0.75rem;color:#ef4444;">✕</button>' +
            '</div>' +
        '</div>';
    return div;
}

document.getElementById('manage-queue-list').addEventListener('click', async e => {
    const btn = e.target.closest('button');
    if (!btn) return;

    if (btn.classList.contains('status-btn')) {
        const songId = btn.dataset.song, status = btn.dataset.status;
        try {
            await apiRequest('PATCH', '/api/v1/songbook/queue/songs/' + songId + '/status', { status });
            const song = queueData.find(s => s.id === songId);
            if (song) song.status = status;
            renderQueue();
        } catch (err) { Toast.show(err.message, 'danger'); }
    }

    if (btn.classList.contains('delete-btn')) {
        if (!confirm('이 곡을 삭제하시겠습니까?')) return;
        const songId = btn.dataset.song;
        try {
            await apiRequest('DELETE', '/api/v1/songbook/queue/songs/' + songId);
            queueData = queueData.filter(s => s.id !== songId);
            renderQueue();
            Toast.show('삭제되었습니다', 'success');
        } catch (err) { Toast.show(err.message, 'danger'); }
    }

    if (btn.classList.contains('move-up-btn') || btn.classList.contains('move-down-btn')) {
        const idx = parseInt(btn.dataset.idx);
        const swapIdx = btn.classList.contains('move-up-btn') ? idx - 1 : idx + 1;
        if (swapIdx < 0 || swapIdx >= queueData.length) return;
        const a = queueData[idx], b = queueData[swapIdx];
        try {
            await Promise.all([
                apiRequest('PATCH', '/api/v1/songbook/queue/songs/' + a.id + '/position', { position: b.position }),
                apiRequest('PATCH', '/api/v1/songbook/queue/songs/' + b.id + '/position', { position: a.position })
            ]);
            const tmp = a.position; a.position = b.position; b.position = tmp;
            queueData.sort((x, y) => x.position - y.position || x.createdAt.localeCompare(y.createdAt));
            renderQueue();
        } catch (err) { Toast.show(err.message, 'danger'); }
    }

    if (btn.classList.contains('memo-btn')) {
        const songId = btn.dataset.song;
        const song = queueData.find(s => s.id === songId);
        const memo = prompt('메모 (비워두면 삭제):', song?.memo || '');
        if (memo === null) return;
        try {
            await apiRequest('PATCH', '/api/v1/songbook/queue/songs/' + songId + '/memo', { memo: memo || null });
            if (song) song.memo = memo || null;
            renderQueue();
        } catch (err) { Toast.show(err.message, 'danger'); }
    }
});

// ── WebSocket ─────────────────────────────────────────────────────────────────

function connectWebSocket() {
    const proto = location.protocol === 'https:' ? 'wss:' : 'ws:';
    const ws = new WebSocket(proto + '//' + location.host + '/ws/songbook?chzzkId=' + chzzkId);
    ws.addEventListener('message', e => {
        try {
            const msg = JSON.parse(e.data);
            if (msg.event === 'QUEUE_UPDATE') {
                const idx = queueData.findIndex(s => s.id === msg.song.id);
                if (idx >= 0) queueData[idx] = msg.song; else queueData.push(msg.song);
                queueData.sort((a, b) => a.position - b.position || a.createdAt.localeCompare(b.createdAt));
                renderQueue();
            } else if (msg.event === 'SONG_DELETED') {
                queueData = queueData.filter(s => s.id !== msg.songId);
                renderQueue();
            }
        } catch (err) { console.warn(err); }
    });
    ws.addEventListener('close', () => setTimeout(connectWebSocket, 3000));
}

function escHtml(s) {
    return String(s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

init();
