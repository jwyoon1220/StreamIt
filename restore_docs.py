import os

base_dir = "c:\\Users\\me\\IdeaProjects\\StreamIt\\web\\src\\main\\resources\\templates"

with open(os.path.join(base_dir, "security.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/header :: head('보안 정책')}"></head>
<body>
    <div id="app">
        <header th:replace="~{fragments/header :: header}"></header>
        <main class="main-content">
            <div class="document-container glass-card">
                <h1 class="document-title">StreamIt 보안 정책 (Security Policy)</h1>
                <div class="document-content">
                    <h2>1. 개요 및 보안 철학</h2>
                    <p>StreamIt 시스템은 사용자의 방송 및 개인정보 데이터를 보호하기 위해 설계 단계부터 Zero-Trust 보안 모델을 채택하고 있습니다. 모든 중요 정보는 데이터베이스 저장 시점에 고성능 암호화 메커니즘을 적용하며, 인프라 계층과 응용 계층 전반에 걸쳐 이중 검증 절차를 수행합니다.</p>
                    
                    <h2>2. 개인정보 암호화 및 검색 인덱싱 (Blind Indexing)</h2>
                    <p>사용자의 이메일, 전화번호 등 개인식별정보(PII)는 AES-256-GCM 알고리즘으로 암호화되어 저장됩니다. 평문 검색으로 인한 정보 유출을 방지하기 위해 HMAC-SHA256 기반의 Blind Index를 별도로 생성하여 원본 데이터 복호화 없이 빠르고 안전하게 검색을 수행합니다.</p>
                    
                    <h2>3. JWT 인증 및 Refresh Token Rotation (RTR)</h2>
                    <p>StreamIt은 세션 탈취 방지를 위하여 RTR 패턴을 적용한 JWT 시스템을 운용합니다.</p>
                    <ul>
                        <li><strong>HttpOnly / Secure / SameSite=Strict 쿠키</strong>: 인증 토큰은 자바스크립트 접근이 완전 차단된 HttpOnly 쿠키로 주입되어 XSS 토큰 탈취를 방지합니다.</li>
                        <li><strong>Short-Lived Access Token</strong>: Access Token은 15분간 유효하며 RSA-256 비대칭키 서명을 통해 검증됩니다.</li>
                        <li><strong>Refresh Token Rotation</strong>: Refresh Token 사용 시 기존 토큰은 즉각 폐기되며 새로운 토큰 쌍이 발급됩니다. 중복 사용(Reuse)이 감지되면 해당 사용자 세션 패밀리 전체가 차단됩니다.</li>
                    </ul>
                    
                    <h2>4. IP 바인딩 및 어드민 세션 강화</h2>
                    <p>어드민 계정(ROLE_ADMIN, ROLE_SUPER_ADMIN)에 발행되는 토큰에는 최초 발급 시점의 IP 주소가 하드 바인딩됩니다. 토큰이 유출되더라도 타 IP 환경에서는 요청이 즉각 거부됩니다.</p>
                    
                    <h2>5. 취약점 제보 안내</h2>
                    <p>보안 취약점을 발견하신 경우 <a href="mailto:contact@parin.asia" style="color: var(--primary);">contact@parin.asia</a>로 제보해 주시기 바라며, 수신 후 24시간 이내에 확인 조치 및 응답을 드립니다.</p>
                </div>
            </div>
        </main>
        <footer th:replace="~{fragments/footer :: footer}"></footer>
    </div>
</body>
</html>""")

with open(os.path.join(base_dir, "terms.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/header :: head('이용약관')}"></head>
<body>
    <div id="app">
        <header th:replace="~{fragments/header :: header}"></header>
        <main class="main-content">
            <div class="document-container glass-card">
                <h1 class="document-title">StreamIt 서비스 이용약관</h1>
                <div class="document-content">
                    <h2>제 1 조 (목적)</h2>
                    <p>본 약관은 StreamIt(이하 "회사" 또는 "서비스")이 제공하는 인터넷 관련 서비스의 이용 조건 및 절차, 이용자와 회사의 권리, 의무 및 책임 사항을 규정함을 목적의 목적으로 합니다.</p>
                    
                    <h2>제 2 조 (용어의 정의)</h2>
                    <ul>
                        <li>"서비스"란 회사가 제공하는 방송 지원, 노래책 관리, 커미션 중개 및 관련 제반 서비스를 의미합니다.</li>
                        <li>"이용자"란 본 약관에 동의하고 서비스를 이용하는 회원 및 비회원을 말합니다.</li>
                    </ul>
                    
                    <h2>제 3 조 (약관의 효력 및 변경)</h2>
                    <p>본 약관은 서비스 화면에 게시함으로써 효력이 발생하며, 회사는 관련 법령을 위배하지 않는 범위에서 본 약관을 개정할 수 있습니다.</p>
                </div>
            </div>
        </main>
        <footer th:replace="~{fragments/footer :: footer}"></footer>
    </div>
</body>
</html>""")

with open(os.path.join(base_dir, "privacy.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/header :: head('개인정보처리방침')}"></head>
<body>
    <div id="app">
        <header th:replace="~{fragments/header :: header}"></header>
        <main class="main-content">
            <div class="document-container glass-card">
                <h1 class="document-title">개인정보처리방침</h1>
                <div class="document-content">
                    <h2>1. 개인정보 수집 항목 및 목적</h2>
                    <p>StreamIt 서비스는 최소한의 개인정보만을 수집하며, 수집된 정보는 서비스 제공, 본인 인증 및 고객 지원 목적으로만 활용됩니다.</p>
                    
                    <h2>2. 개인정보의 보유 및 파기 기간</h2>
                    <p>원칙적으로 개인정보 수집 및 이용 목적이 달성된 후에는 해당 정보를 지체 없이 파기합니다. 단, 관계 법령의 규정에 의하여 보존할 필요가 있는 경우 지정된 기간 동안 보관합니다.</p>
                    
                    <h2>3. 회원 탈퇴 후 유예기간 및 데이터 처리</h2>
                    <p>회원 탈퇴 요청 시 계정은 즉시 'WITHDRAWN' 상태로 변경되며, 부정 이용 방지 및 개인정보 유출 시 통지 조치(ISMS-P)를 위하여 30일간 데이터를 암호화 보관 후 완전 파기 처리됩니다.</p>
                </div>
            </div>
        </main>
        <footer th:replace="~{fragments/footer :: footer}"></footer>
    </div>
</body>
</html>""")

with open(os.path.join(base_dir, "license.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/header :: head('라이선스')}"></head>
<body>
    <div id="app">
        <header th:replace="~{fragments/header :: header}"></header>
        <main class="main-content">
            <div class="document-container glass-card">
                <h1 class="document-title">GNU GPL 3.0 License (라이선스 전문)</h1>
                <div class="document-content">
                    <div class="alert alert-info" style="display: block;">
                        <strong>라이선스 고지:</strong> StreamIt 프로젝트의 모든 코드, 스크립트 및 웹 인터페이스 구성 요소는 GNU General Public License v3.0 라이선스 규정을 준수합니다.
                    </div>
                    <pre style="max-height: 400px; overflow-y: scroll; font-size: 0.8rem; line-height: 1.4;">
GNU GENERAL PUBLIC LICENSE
Version 3, 29 June 2007

Copyright (C) 2007 Free Software Foundation, Inc. &lt;https://fsf.org/&gt;
Everyone is permitted to copy and distribute verbatim copies
of this license document, but changing it is not allowed.

                            Preamble

The GNU General Public License is a free, copyleft license for
software and other kinds of works.

The licenses for most software and other practical works are designed
to take away your freedom to share and change the works.  By contrast,
the GNU General Public License is intended to guarantee your freedom to
share and change all versions of a program--to make sure it remains free
software for all its users.
                    </pre>
                </div>
            </div>
        </main>
        <footer th:replace="~{fragments/footer :: footer}"></footer>
    </div>
</body>
</html>""")

with open(os.path.join(base_dir, "open-license.html"), "w", encoding="utf-8") as f:
    f.write("""<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/header :: head('오픈소스 & 아키텍처')}"></head>
<body>
    <div id="app">
        <header th:replace="~{fragments/header :: header}"></header>
        <main class="main-content">
            <div style="max-width: 900px; margin: 0 auto;">
                <div class="glass-card" style="margin-bottom: 2rem; text-align: center; padding: 2.5rem 1.5rem;">
                    <h1 style="font-size: 2rem; font-weight: 800; margin-bottom: 0.8rem; background: linear-gradient(90deg, var(--primary-light), #a855f7); -webkit-background-clip: text; -webkit-text-fill-color: transparent;">
                        오픈소스 기여 및 고성능 시스템 아키텍처
                    </h1>
                    <p style="color: var(--text-muted); max-width: 650px; margin: 0 auto 1.5rem auto; line-height: 1.6;">
                        StreamIt 프로젝트는 투명성과 오픈소스 생태계 존중을 가치로 삼으며, 최신 자바 가상 스레드(Virtual Threads) 기술과 비동기 논블로킹 아키텍처로 설계되었습니다.
                    </p>
                    <a href="https://github.com/jwyoon1220/StreamIt" target="_blank" rel="noopener noreferrer" class="btn btn-primary" style="display: inline-flex; align-items: center; gap: 0.5rem; text-decoration: none;">
                        <svg width="20" height="20" viewBox="0 0 24 24" fill="currentColor">
                            <path fill-rule="evenodd" clip-rule="evenodd" d="M12 2C6.477 2 2 6.484 2 12.017c0 4.425 2.865 8.18 6.839 9.504.5.092.682-.217.682-.483 0-.237-.008-.868-.013-1.703-2.782.605-3.369-1.343-3.369-1.343-.454-1.158-1.11-1.466-1.11-1.466-.908-.62.069-.608.069-.608 1.003.07 1.53 1.032 1.53 1.032.892 1.53 2.341 1.088 2.91.832.092-.647.35-1.088.636-1.338-2.22-.253-4.555-1.113-4.555-4.951 0-1.093.39-1.988 1.029-2.688-.103-.253-.446-1.272.098-2.65 0 0 .84-.27 2.75 1.026A9.564 9.564 0 0112 6.844c.85.004 1.705.115 2.504.337 1.909-1.296 2.747-1.027 2.747-1.027.546 1.379.202 2.398.1 2.651.64.7 1.028 1.595 1.028 2.688 0 3.848-2.339 4.695-4.566 4.943.359.309.678.92.678 1.855 0 1.338-.012 2.419-.012 2.747 0 .268.18.58.688.482A10.019 10.019 0 0022 12.017C22 6.484 17.522 2 12 2z"/>
                        </svg>
                        GitHub 리포지토리 바로가기
                    </a>
                </div>

                <div style="display: grid; grid-template-columns: 1fr 1fr; gap: 1.5rem;">
                    <div class="glass-card">
                        <h3 style="font-size: 1.2rem; font-weight: 700; margin-bottom: 0.8rem; color: var(--primary-light);">🌐 오픈소스 기여 및 라이선스</h3>
                        <p style="font-size: 0.88rem; color: var(--text-muted); line-height: 1.6; margin-bottom: 1rem;">
                            StreamIt의 코드는 <strong>GNU GPL v3.0</strong> 라이선스 하에 자유롭게 공개되며, 커뮤니티의 기여를 언제나 환영합니다.
                        </p>
                        <ul style="font-size: 0.85rem; color: var(--text-secondary); line-height: 1.6; padding-left: 1.2rem;">
                            <li>소스코드 배포 및 자유로운 수정 허용</li>
                            <li>파생 작업물에 대한 동일 라이선스(GPL 3.0) 전파</li>
                            <li>기타 미디어 디자인 저작물: CC BY-NC-SA 4.0</li>
                        </ul>
                    </div>

                    <div class="glass-card">
                        <h3 style="font-size: 1.2rem; font-weight: 700; margin-bottom: 0.8rem; color: var(--success);">⚡ 핵심 아키텍처 강점</h3>
                        <p style="font-size: 0.88rem; color: var(--text-muted); line-height: 1.6; margin-bottom: 1rem;">
                            수천 명의 시청자가 동시 접속해도 멈춤 없는 초저대기시간 실시간 처리를 보장합니다.
                        </p>
                        <ul style="font-size: 0.85rem; color: var(--text-secondary); line-height: 1.6; padding-left: 1.2rem;">
                            <li>JDK 21 Virtual Threads (Loom) 고성능 동시성</li>
                            <li>FastUtil & JCTools 기반 Lock-Free 커스텀 DB Engine</li>
                            <li>AES-256-GCM & Blind Indexing 개인정보 보호</li>
                        </ul>
                    </div>
                </div>
            </div>
        </main>
        <footer th:replace="~{fragments/footer :: footer}"></footer>
    </div>
</body>
</html>""")
