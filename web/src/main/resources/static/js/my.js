(async function () {
    const loading = document.getElementById('my-loading');
    const content = document.getElementById('my-content');
    const unauth  = document.getElementById('my-unauth');

    const user = JSON.parse(localStorage.getItem('user'));
    if (!user) {
        loading.style.display = 'none';
        unauth.style.display = 'block';
        return;
    }

    loading.style.display = 'none';
    content.style.display = 'block';

    const roleLabels = {
        'ROLE_USER': '시청자',
        'ROLE_STREAMER': '스트리머',
        'ROLE_ADMIN': '관리자',
        'ROLE_SUPER_ADMIN': '최고 관리자'
    };
    document.getElementById('my-role').textContent = roleLabels[user.role] || user.role;

    if (user.role === 'ROLE_STREAMER') {
        document.getElementById('streamer-section').style.display = 'block';
        const chzzkId = localStorage.getItem('chzzkId') || '';
        if (chzzkId) {
            document.getElementById('streamer-chzzk-info').textContent =
                '시청자 링크: ' + location.origin + '/songbook/' + chzzkId;
        }
    } else if (user.role === 'ROLE_USER') {
        document.getElementById('become-streamer-section').style.display = 'block';
    }

    document.getElementById('copy-viewer-link-btn')?.addEventListener('click', function () {
        const chzzkId = localStorage.getItem('chzzkId') || '';
        if (!chzzkId) { Toast.show('치지직 채널 정보가 없습니다', 'warning'); return; }
        navigator.clipboard.writeText(location.origin + '/songbook/' + chzzkId)
            .then(() => Toast.show('링크가 복사되었습니다!', 'success'))
            .catch(() => Toast.show('복사 실패', 'danger'));
    });

    const form = document.getElementById('become-streamer-form');
    if (form) {
        form.addEventListener('submit', async function (e) {
            e.preventDefault();
            const url = document.getElementById('chzzk-url').value.trim();
            try {
                const res = await apiRequest('POST', '/api/v1/profile/become-streamer', { chzzkChannelUrl: url });
                if (res?.data) {
                    const d = res.data;
                    state.user = { userId: d.userId, role: d.role };
                    localStorage.setItem('user', JSON.stringify(state.user));
                    const chzzkId = url.replace('https://chzzk.naver.com/', '');
                    localStorage.setItem('chzzkId', chzzkId);
                    Toast.show('스트리머로 전환되었습니다!', 'success');
                    setTimeout(() => location.reload(), 1200);
                }
            } catch (err) {
                Toast.show(err.message, 'danger');
            }
        });
    }
})();
