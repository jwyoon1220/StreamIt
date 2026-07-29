import os

base_dir = "c:\\Users\\me\\IdeaProjects\\StreamIt\\web\\src\\main\\resources\\templates"
os.makedirs(os.path.join(base_dir, "fragments"), exist_ok=True)

with open(os.path.join(base_dir, "fragments", "header.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:fragment="head(title)">
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title th:text="${title} + ' | StreamIt'">StreamIt</title>
    <link href="https://fonts.googleapis.com/css2?family=Pretendard:wght@400;500;600;700;800&display=swap" rel="stylesheet">
    <link rel="stylesheet" th:href="@{/css/style.css}">
    <link rel="icon" type="image/x-icon" th:href="@{/favicon.ico}">
</head>
<body>
    <header th:fragment="header" class="navbar">
        <a href="/" class="nav-brand">
            <svg class="brand-logo" width="32" height="32" viewBox="0 0 32 32" fill="none" xmlns="http://www.w3.org/2000/svg" style="vertical-align: middle;">
              <rect width="32" height="32" rx="8" fill="url(#brand-grad)" />
              <path d="M12 9.5L22 16L12 22.5V9.5Z" fill="white" />
              <circle cx="23" cy="23" r="6" fill="#10B981" />
              <path d="M23 20V23L21.5 24L23 26" stroke="white" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"/>
              <defs>
                <linearGradient id="brand-grad" x1="0" y1="0" x2="32" y2="32" gradientUnits="userSpaceOnUse">
                  <stop stop-color="#6366F1" />
                  <stop offset="1" stop-color="#A855F7" />
                </linearGradient>
              </defs>
            </svg>
            <span>StreamIt</span>
        </a>
        <nav class="nav-links">
            <a href="/" th:classappend="${activeNav == 'home'} ? 'active' : ''" class="nav-item">홈</a>
            
            <a href="/admin-dashboard" class="nav-item admin-only" style="display:none;" th:classappend="${activeNav == 'dashboard'} ? 'active' : ''">대시보드</a>
            <a href="/admin-invitations" class="nav-item admin-only" style="display:none;" th:classappend="${activeNav == 'invitations'} ? 'active' : ''">초대 생성</a>
            
            <button id="theme-toggle" class="theme-toggle-btn" data-action="toggle-theme"></button>
            
            <span class="user-badge auth-only" style="display:none; margin-right: 0.5rem; font-size: 0.85rem; color: var(--primary-light);"></span>
            <button class="nav-item auth-only" style="display:none; background:none; border:none; cursor:pointer; font-size:0.9rem;" data-action="logout">로그아웃</button>
            
            <a href="/login" class="nav-item unauth-only" style="display:none;" th:classappend="${activeNav == 'login'} ? 'active' : ''">로그인</a>
            <a href="/signup" class="nav-btn unauth-only" style="display:none;">시작하기</a>
        </nav>
    </header>
</body>
</html>""")

with open(os.path.join(base_dir, "fragments", "footer.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<body>
    <footer th:fragment="footer" class="footer">
        <div class="footer-grid">
            <div class="footer-col">
                <h4>StreamIt</h4>
                <p style="font-size: 0.85rem; color: var(--text-muted); margin-top: 0.5rem;">
                    스트리머의 방송 활동을 돕는 노래책 관리 및 커미션 매칭 서비스.
                </p>
            </div>
            <div class="footer-col">
                <h4>바로가기</h4>
                <ul>
                    <li><a href="/security">보안 정책 (SECURITY.md)</a></li>
                    <li><a href="/license">라이선스 (GNU GPL 3.0)</a></li>
                    <li><a href="/open-license">오픈소스 & 아키텍처</a></li>
                </ul>
            </div>
            <div class="footer-col">
                <h4>법적 고지</h4>
                <ul>
                    <li><a href="/terms">이용약관</a></li>
                    <li><a href="/privacy">개인정보처리방침</a></li>
                </ul>
            </div>
            <div class="footer-col">
                <h4>연락처</h4>
                <p style="font-size: 0.85rem; color: var(--text-secondary);">
                    이메일: <a href="mailto:contact@parin.asia" style="color: var(--primary);">contact@parin.asia</a>
                </p>
            </div>
        </div>
        <div class="footer-bottom">
            <p>&copy; 2026 StreamIt. All code licensed under GNU GPL 3.0.</p>
            <p>기타 저작물 라이선스: CC BY-NC-SA 4.0</p>
        </div>
        <script th:src="@{/js/app.js}"></script>
    </footer>
</body>
</html>""")

with open(os.path.join(base_dir, "index.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/header :: head('홈')}"></head>
<body>
    <div id="app">
        <header th:replace="~{fragments/header :: header}"></header>
        <main class="main-content">
            <section class="hero-section">
                <h1 class="hero-title">스트리머를 위한 방송 지원 플랫폼</h1>
                <p class="hero-subtitle">
                    방송 신청곡을 관리하는 노래책 시스템부터, 편리한 커미션 중개 시스템까지.<br>
                    군사 수준의 강력한 보안과 가상 스레드 기반 고성능 아키텍처로 안전하고 신속하게 방송을 서포트합니다.
                </p>
                <div class="hero-cta">
                    <a href="/signup" class="btn btn-primary">지금 무료 회원가입</a>
                    <a href="/security" class="btn btn-secondary">보안 아키텍처 상세</a>
                </div>
            </section>
            
            <div class="feature-grid">
                <div class="feature-card">
                    <div class="feature-icon">🎵</div>
                    <h3>노래책 신청곡 관리</h3>
                    <p>스트리머와 시청자가 양방향으로 연동하여 실시간 신청곡 접수 및 완료 목록을 직관적으로 관리할 수 있습니다.</p>
                </div>
                <div class="feature-card">
                    <div class="feature-icon">💼</div>
                    <h3>커미션 매칭 시스템</h3>
                    <p>스트리머와 의뢰자를 안전하게 매칭해 정산 및 산출물 전송을 간편하고 투명하게 제어합니다.</p>
                </div>
                <div class="feature-card">
                    <div class="feature-icon">🛡️</div>
                    <h3>군사 수준의 보안</h3>
                    <p>AES-256-GCM 암호화, HMAC 기반 검색 인덱싱, 토큰 탈취를 방지하는 RTR 패턴 등 완벽한 데이터 주권을 보장합니다.</p>
                </div>
            </div>
        </main>
        <footer th:replace="~{fragments/footer :: footer}"></footer>
    </div>
</body>
</html>""")

with open(os.path.join(base_dir, "login.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/header :: head('로그인')}"></head>
<body>
    <div id="app">
        <header th:replace="~{fragments/header :: header}"></header>
        <main class="main-content">
            <div class="auth-container glass-card">
                <div class="auth-header">
                    <h2>환영합니다</h2>
                    <p style="color: var(--text-muted); font-size: 0.9rem;">StreamIt 서비스 계정 로그인</p>
                </div>
                
                <div class="auth-tabs">
                    <div class="auth-tab active" data-action="switch-auth-tab" data-tab="login">로그인</div>
                    <div class="auth-tab" data-action="switch-auth-tab" data-tab="signup">회원가입</div>
                </div>
                
                <div id="auth-alert-container"></div>
                
                <form id="auth-form" data-type="login">
                    <div class="form-group">
                        <label for="auth-email">이메일 주소</label>
                        <div class="input-wrapper">
                            <input type="email" id="auth-email" class="form-input" placeholder="user@example.com" required>
                        </div>
                    </div>
                    
                    <div class="form-group">
                        <label for="auth-password">비밀번호</label>
                        <input type="password" id="auth-password" class="form-input" placeholder="••••••••••••" required>
                    </div>
                    
                    <button type="submit" class="form-submit-btn">로그인</button>
                </form>
                
                <div style="text-align: center; margin-top: 1.5rem; font-size: 0.85rem;">
                    <a href="/admin-login" style="color: var(--text-muted); text-decoration: none;">어드민 계정으로 로그인하시겠습니까?</a>
                </div>
            </div>
        </main>
        <footer th:replace="~{fragments/footer :: footer}"></footer>
    </div>
</body>
</html>""")

with open(os.path.join(base_dir, "signup.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/header :: head('회원가입')}"></head>
<body>
    <div id="app">
        <header th:replace="~{fragments/header :: header}"></header>
        <main class="main-content">
            <div class="auth-container glass-card">
                <div class="auth-header">
                    <h2>회원가입</h2>
                    <p style="color: var(--text-muted); font-size: 0.9rem;">StreamIt 신규 계정 생성</p>
                </div>
                
                <div class="auth-tabs">
                    <div class="auth-tab" data-action="switch-auth-tab" data-tab="login">로그인</div>
                    <div class="auth-tab active" data-action="switch-auth-tab" data-tab="signup">회원가입</div>
                </div>
                
                <div id="auth-alert-container"></div>
                
                <form id="auth-form" data-type="signup">
                    <div class="form-group">
                        <label for="auth-email">이메일 주소</label>
                        <div class="input-wrapper">
                            <input type="email" id="auth-email" class="form-input" placeholder="user@example.com" required>
                            <button type="button" class="input-action-btn" data-action="request-verification-code">인증 요청</button>
                        </div>
                    </div>
                    
                    <div class="form-group" id="group-code">
                        <label for="auth-code">이메일 인증 코드 (6자리)</label>
                        <input type="text" id="auth-code" class="form-input" placeholder="000000" maxlength="6" required>
                    </div>
                    <div class="form-group">
                        <label for="auth-name">사용자 닉네임 / 이름</label>
                        <input type="text" id="auth-name" class="form-input" placeholder="홍길동" required>
                    </div>
                    
                    <div class="form-group">
                        <label for="auth-password">비밀번호</label>
                        <input type="password" id="auth-password" class="form-input" placeholder="••••••••••••" required>
                        <p style="font-size:0.75rem; color:var(--text-muted); margin-top:0.3rem;">비밀번호는 12자 이상이어야 하며 대소문자, 숫자, 특수문자를 모두 포함해야 합니다.</p>
                    </div>
                    
                    <button type="submit" class="form-submit-btn">회원가입 완료</button>
                </form>
            </div>
        </main>
        <footer th:replace="~{fragments/footer :: footer}"></footer>
    </div>
</body>
</html>""")

with open(os.path.join(base_dir, "admin-login.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/header :: head('어드민 로그인')}"></head>
<body>
    <div id="app">
        <header th:replace="~{fragments/header :: header}"></header>
        <main class="main-content">
            <div class="auth-container glass-card">
                <div class="auth-header">
                    <h2>어드민 시스템 로그인</h2>
                    <p style="color: var(--text-muted); font-size: 0.9rem;">StreamIt 관리자 패널 인증</p>
                </div>
                
                <div class="alert alert-info" style="font-size:0.8rem; line-height:1.4; display: block;">
                    <strong>초기 어드민 계정 안내:</strong><br>
                    아이디(이메일): <code>me@parin.asia</code><br>
                    비밀번호: <code>!cjsqnrk82</code>
                </div>
                
                <div id="admin-alert-container"></div>
                
                <form id="admin-login-form">
                    <div class="form-group">
                        <label for="admin-email">관리자 이메일</label>
                        <input type="email" id="admin-email" class="form-input" value="me@parin.asia" placeholder="me@parin.asia" required>
                    </div>
                    <div class="form-group">
                        <label for="admin-password">비밀번호</label>
                        <input type="password" id="admin-password" class="form-input" value="!cjsqnrk82" placeholder="••••••••••••" required>
                    </div>
                    
                    <button type="submit" class="form-submit-btn" style="background: linear-gradient(90deg, var(--primary) 0%, #a855f7 100%);">
                        관리자 로그인
                    </button>
                </form>
            </div>
        </main>
        <footer th:replace="~{fragments/footer :: footer}"></footer>
    </div>
</body>
</html>""")

with open(os.path.join(base_dir, "admin-dashboard.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/header :: head('어드민 대시보드')}"></head>
<body>
    <div id="app">
        <header th:replace="~{fragments/header :: header}"></header>
        <main class="main-content">
            <div style="max-width: 1000px; margin: 0 auto;">
                <div class="glass-card" style="margin-bottom: 2rem; display: flex; justify-content: space-between; align-items: center;">
                    <div>
                        <h1 style="font-size: 1.8rem; font-weight: 800; margin-bottom: 0.3rem;">어드민 통합 관제 대시보드</h1>
                        <p style="color: var(--text-muted); font-size: 0.85rem;">시스템 사용자 승인, 보안 감사 로그 통제 및 침해사고 비상 통지 패널</p>
                    </div>
                    <div>
                        <a href="/admin-invitations" class="btn btn-primary" style="font-size: 0.85rem;">+ 신규 어드민 초대</a>
                    </div>
                </div>
                
                <div id="dashboard-alert-container"></div>
                
                <div style="display: grid; grid-template-columns: 2fr 1fr; gap: 1.5rem; margin-bottom: 2rem;">
                    <div class="glass-card">
                        <h3 style="font-size: 1.1rem; font-weight: 700; margin-bottom: 1rem; color: var(--primary-light);">대기 중인 신규 가입 승인 요청</h3>
                        <div id="pending-users-list" data-auto-load="true">
                            <div style="text-align: center; padding: 2rem; color: var(--text-muted);">
                                데이터를 불러오는 중입니다...
                            </div>
                        </div>
                    </div>
                    
                    <div class="glass-card" style="border-left: 4px solid var(--danger);">
                        <h3 style="font-size: 1.1rem; font-weight: 700; margin-bottom: 0.5rem; color: var(--danger);">비상 침해사고 전파 (ISMS-P)</h3>
                        <p style="font-size: 0.8rem; color: var(--text-muted); margin-bottom: 1rem;">
                            개인정보 유출 및 보안 사고 발생 시 개인정보보호법 제34조에 따라 탈퇴 후 30일 이내 대상자를 포함하여 비상 알림을 즉각 발송합니다.
                        </p>
                        <form id="breach-form">
                            <div class="form-group">
                                <label for="breach-reason">사고 원인 / 제목</label>
                                <input type="text" id="breach-reason" class="form-input" placeholder="DB 인프라 일시적 접근 시도 감지" required>
                            </div>
                            <div class="form-group">
                                <label for="breach-details">상세 내용 및 조치 사항</label>
                                <textarea id="breach-details" class="form-input" style="height: 80px; resize: vertical;" placeholder="보안팀 조치 완료 및 세션 강제 종료 안내" required></textarea>
                            </div>
                            <button type="submit" class="form-submit-btn" style="background: var(--danger); color: white;">
                                🚨 침해사고 알림 즉시 발송
                            </button>
                        </form>
                    </div>
                </div>
            </div>
        </main>
        <footer th:replace="~{fragments/footer :: footer}"></footer>
    </div>
</body>
</html>""")

with open(os.path.join(base_dir, "admin-invitations.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/header :: head('관리자 초대')}"></head>
<body>
    <div id="app">
        <header th:replace="~{fragments/header :: header}"></header>
        <main class="main-content">
            <div class="auth-container glass-card" style="max-width: 600px;">
                <h2 style="font-size: 1.5rem; font-weight: 800; margin-bottom: 0.5rem;">신규 관리자 초대장 발급</h2>
                <p style="color: var(--text-muted); font-size: 0.85rem; margin-bottom: 1.5rem;">발급된 초대 토큰은 24시간 동안 유효합니다.</p>
                
                <div id="invitation-alert-container"></div>
                
                <form id="invitation-form">
                    <div class="form-group">
                        <label for="invite-email">초대할 대상 이메일</label>
                        <input type="email" id="invite-email" class="form-input" placeholder="new-admin@streamit.asia" required>
                    </div>
                    <div class="form-group">
                        <label for="invite-role">역할 등급</label>
                        <select id="invite-role" class="form-input" style="height: 44px; display: block;" required>
                            <option value="ROLE_ADMIN">일반 관리자 (ROLE_ADMIN)</option>
                            <option value="ROLE_SUPER_ADMIN">최고 관리자 (ROLE_SUPER_ADMIN)</option>
                        </select>
                    </div>
                    <button type="submit" class="form-submit-btn">초대 이메일 발송</button>
                </form>
                
                <div class="alert alert-info" style="margin-top: 1.5rem; font-size:0.8rem; display: block;">
                    <strong>안내:</strong> 실제 이메일 발송 인프라는 stub 상태입니다. 발급된 가입용 비밀 토큰은 <strong>서버 애플리케이션 콘솔 로그</strong>에 안전하게 기록되므로 개발 시 해당 로그를 참조하시기 바랍니다.
                </div>
            </div>
        </main>
        <footer th:replace="~{fragments/footer :: footer}"></footer>
    </div>
</body>
</html>""")
