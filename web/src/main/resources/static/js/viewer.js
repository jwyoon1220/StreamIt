const CHZZK_ID = document.querySelector('main[data-chzzk-id]')?.dataset.chzzkId || '';

let selectedTrack = null;
let queueData = [];

const statusLabels = {
    PENDING:  { text: '대기중',    color: '#6366f1' },
    APPROVED: { text: '승인됨',    color: '#10b981' },
    PLAYING:  { text: '재생중 🎵', color: '#f59e0b' },
    PLAYED:   { text: '완료',      color: '#6b7280' },
    REJECTED: { text: '거절됨',    color: '#ef4444' }
};

async function init() {
    const user = JSON.parse(localStorage.getItem('user'));
    if (user) {
        document.getElementById('req-name').value = user.userId?.split('@')[0] || '';
    }
    await Promise.all([checkSession(), loadQueue()]);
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
            badge.innerHTML = '<span style="width:8px;height:8px;border-radius:50%;background:#10b981;display:inline-block;"></span> 신청 받는 중';
            document.getElementById('request-form-wrap').style.display = 'block';
            document.getElementById('request-closed').style.display = 'none';
        } else {
            badge.style.background = 'rgba(107,114,128,0.15)';
            badge.style.color = '#6b7280';
            badge.innerHTML = '신청 마감';
            document.getElementById('request-form-wrap').style.display = 'none';
            document.getElementById('request-closed').style.display = 'block';
        }
    } catch (e) { console.error(e); }
}

async function loadQueue() {
    try {
        const res = await fetch('/api/v1/songbook/' + CHZZK_ID + '/queue');
        const d = await res.json();
        queueData = d.data || [];
        renderQueue(queueData);
    } catch (e) {
        document.getElementById('queue-loading').textContent = '불러오기 실패';
    }
}

function renderQueue(songs) {
    const loading = document.getElementById('queue-loading');
    const empty   = document.getElementById('queue-empty');
    const list    = document.getElementById('queue-list');

    loading.style.display = 'none';
    list.querySelectorAll('.queue-item').forEach(el => el.remove());

    if (songs.length === 0) { empty.style.display = 'block'; return; }
    empty.style.display = 'none';
    songs.forEach(song => list.appendChild(createSongCard(song)));
}

function createSongCard(song) {
    const st = statusLabels[song.status] || { text: song.status, color: '#6366f1' };
    const div = document.createElement('div');
    div.className = 'glass-card queue-item';
    div.dataset.id = song.id;
    div.style.cssText = 'padding:1rem;border-radius:14px;display:flex;align-items:center;gap:1rem;';
    const sourceIcon = { WEB: '🌐', CHAT: '💬', DONATION: '💝' }[song.source] || '';

    const cover = song.coverUrl
        ? '<img src="' + escHtml(song.coverUrl) + '" alt="" width="52" height="52" style="border-radius:8px;object-fit:cover;flex-shrink:0;">'
        : '<div style="width:52px;height:52px;border-radius:8px;background:var(--bg-secondary);flex-shrink:0;display:flex;align-items:center;justify-content:center;font-size:1.4rem;">🎵</div>';

    div.innerHTML = cover +
        '<div style="flex:1;min-width:0;">' +
            '<div style="font-weight:600;font-size:0.95rem;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">' + escHtml(song.title) + '</div>' +
            '<div style="font-size:0.8rem;color:var(--text-muted);">' + escHtml(song.artist || '') + '</div>' +
            '<div style="font-size:0.78rem;color:var(--text-muted);margin-top:0.2rem;">' + sourceIcon + ' ' + escHtml(song.requestedBy) + '</div>' +
        '</div>' +
        '<span style="background:' + st.color + '20;color:' + st.color + ';padding:0.25rem 0.6rem;border-radius:20px;font-size:0.75rem;font-weight:600;white-space:nowrap;">' + st.text + '</span>';
    return div;
}

document.getElementById('spotify-search-btn').addEventListener('click', searchSpotify);
document.getElementById('spotify-search-input').addEventListener('keydown', e => {
    if (e.key === 'Enter') searchSpotify();
});

async function searchSpotify() {
    const q = document.getElementById('spotify-search-input').value.trim();
    if (!q) return;
    const btn = document.getElementById('spotify-search-btn');
    btn.disabled = true; btn.textContent = '...';
    try {
        const res = await fetch('/api/v1/songbook/search/spotify?q=' + encodeURIComponent(q));
        const d = await res.json();
        renderSpotifyResults(d.data || []);
    } catch (e) { Toast.show('Spotify 검색 실패', 'danger'); }
    finally { btn.disabled = false; btn.textContent = '검색'; }
}

function renderSpotifyResults(tracks) {
    const container = document.getElementById('spotify-results');
    container.innerHTML = '';
    if (tracks.length === 0) {
        container.style.display = 'block';
        container.innerHTML = '<div style="padding:1rem;text-align:center;color:var(--text-muted);font-size:0.85rem;">결과 없음</div>';
        return;
    }
    container.style.display = 'block';
    tracks.forEach(track => {
        const item = document.createElement('div');
        item.style.cssText = 'display:flex;align-items:center;gap:0.75rem;padding:0.65rem 0.75rem;cursor:pointer;border-bottom:1px solid var(--border);';
        item.innerHTML =
            (track.coverUrl ? '<img src="' + escHtml(track.coverUrl) + '" alt="" width="36" height="36" style="border-radius:4px;flex-shrink:0;">' : '') +
            '<div style="flex:1;min-width:0;">' +
                '<div style="font-size:0.85rem;font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;">' + escHtml(track.name) + '</div>' +
                '<div style="font-size:0.75rem;color:var(--text-muted);">' + escHtml(track.artist) + ' · ' + escHtml(track.album) + '</div>' +
            '</div>';
        item.addEventListener('mouseenter', () => item.style.background = 'var(--bg-secondary)');
        item.addEventListener('mouseleave', () => item.style.background = '');
        item.addEventListener('click', () => selectTrack(track));
        container.appendChild(item);
    });
}

function selectTrack(track) {
    selectedTrack = track;
    document.getElementById('req-title').value = track.name;
    document.getElementById('req-artist').value = track.artist;

    const sel = document.getElementById('selected-track');
    sel.style.display = 'flex';
    document.getElementById('selected-title').textContent = track.name;
    document.getElementById('selected-artist').textContent = track.artist + ' · ' + track.album;
    const cover = document.getElementById('selected-cover');
    if (track.coverUrl) { cover.src = track.coverUrl; cover.style.display = 'block'; }

    document.getElementById('spotify-results').style.display = 'none';
    document.getElementById('manual-input-section').style.display = 'none';
}

document.getElementById('clear-track-btn').addEventListener('click', () => {
    selectedTrack = null;
    document.getElementById('selected-track').style.display = 'none';
    document.getElementById('manual-input-section').style.display = 'block';
    document.getElementById('req-title').value = '';
    document.getElementById('req-artist').value = '';
});

document.getElementById('submit-request-btn').addEventListener('click', async () => {
    const name  = document.getElementById('req-name').value.trim();
    const title = document.getElementById('req-title').value.trim();
    const artist = document.getElementById('req-artist').value.trim();

    if (!name) { Toast.show('닉네임을 입력해 주세요', 'warning'); return; }
    if (!title) { Toast.show('곡 제목을 입력해 주세요', 'warning'); return; }

    const btn = document.getElementById('submit-request-btn');
    btn.disabled = true;
    try {
        const body = { name, title, artist: artist || null };
        if (selectedTrack) {
            body.spotifyId  = selectedTrack.id;
            body.spotifyUrl = selectedTrack.externalUrl;
            body.coverUrl   = selectedTrack.coverUrl;
            body.album      = selectedTrack.album;
        }
        await apiRequest('POST', '/api/v1/songbook/' + CHZZK_ID + '/request', body);
        Toast.show('신청이 완료되었습니다!', 'success');
        document.getElementById('req-title').value = '';
        document.getElementById('req-artist').value = '';
        document.getElementById('clear-track-btn').click();
    } catch (err) {
        Toast.show(err.message, 'danger');
    } finally {
        btn.disabled = false;
    }
});

function connectWebSocket() {
    const proto = location.protocol === 'https:' ? 'wss:' : 'ws:';
    const ws = new WebSocket(proto + '//' + location.host + '/ws/songbook?chzzkId=' + CHZZK_ID);
    ws.addEventListener('message', e => {
        try {
            const msg = JSON.parse(e.data);
            if (msg.event === 'QUEUE_UPDATE') {
                const existing = queueData.findIndex(s => s.id === msg.song.id);
                if (existing >= 0) queueData[existing] = msg.song; else queueData.push(msg.song);
                const active = queueData.filter(s => ['PENDING','APPROVED','PLAYING'].includes(s.status));
                active.sort((a, b) => a.position - b.position || a.createdAt.localeCompare(b.createdAt));
                renderQueue(active);
            } else if (msg.event === 'SONG_DELETED') {
                queueData = queueData.filter(s => s.id !== msg.songId);
                renderQueue(queueData.filter(s => ['PENDING','APPROVED','PLAYING'].includes(s.status)));
            } else if (msg.event === 'SESSION_STARTED' || msg.event === 'SESSION_STOPPED') {
                checkSession();
            }
        } catch (err) { console.warn('WS parse error', err); }
    });
    ws.addEventListener('close', () => setTimeout(connectWebSocket, 3000));
}

document.getElementById('queue-search').addEventListener('input', e => {
    const q = e.target.value.toLowerCase();
    document.querySelectorAll('.queue-item').forEach(el => {
        el.style.display = el.textContent.toLowerCase().includes(q) ? '' : 'none';
    });
});

function escHtml(s) {
    return String(s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

init();
