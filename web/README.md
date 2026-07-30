# web

Stream It! HTTP 서버. Spring Boot 3.5.3, 포트 8080.

비즈니스 로직은 `UdsClient`를 통해 `db` 프로세스에 요청을 보내고 결과를 받는다.
SQL을 직접 실행하지 않는다 — SQLite 파일 경로도 알지 못한다.

---

## 실행

```bash
./gradlew :web:bootRun
```

`db` 프로세스가 먼저 실행되어 소켓을 열고 있어야 한다.

---

## 설정 (application.yml)

```yaml
server:
  port: 8080

jwt:
  private-key: ${JWT_PRIVATE_KEY_PEM:}      # PKCS#8 PEM 문자열. 빈 값 = ephemeral RSA-2048 (개발용, 재시작 시 토큰 무효)
  public-key: ${JWT_PUBLIC_KEY_PEM:}         # X.509 PEM 문자열
  access-expiration-ms: 900000              # 15분
  refresh-expiration-ms: 604800000          # 7일

crypto:
  data-encryption-key: ${DATA_ENCRYPTION_KEY:}   # base64 AES-256 키 (32바이트). 빈 값 = ephemeral (개발용)
  email-hmac-key: ${EMAIL_HMAC_KEY:}             # HMAC 시크릿. 이메일 검색 인덱스 생성에 사용. 빈 값 = ephemeral

spotify:
  client-id: ${SPOTIFY_CLIENT_ID:}               # Spotify Web API Client ID
  client-secret: ${SPOTIFY_CLIENT_SECRET:}       # Spotify Web API Client Secret (미설정 시 검색 기능 비활성)

ipc:
  socket-path: /tmp/streamit-db.sock        # db 프로세스의 UDS 소켓 경로
```

`ipc.socket-path`는 `db` 모듈의 `UDS_SOCKET_PATH` 환경변수와 일치해야 한다.

### Root Admin 시딩 (환경변수)

| 변수 | 기본값 | 설명 |
|------|--------|------|
| `ROOT_ADMIN_EMAIL` | `me@parin.asia` | 루트 관리자 이메일 |
| `ROOT_ADMIN_PASSWORD_HASH` | `!cjsqnrk82` | 평문 비밀번호 (내부에서 BCrypt cost=12로 해싱) |

서버 기동 시 `AdminSeeder`가 SUPER_ADMIN이 없을 때만 1회 자동 생성한다.

---

## 뷰 아키텍처 (Thymeleaf MVC)

HTML 화면 뷰는 `src/main/resources/templates/` 하위에 위치하며, `ViewController.kt`가 URL별로 Thymeleaf 템플릿을 반환한다.

| URL 경로 | 템플릿 파일 | 설명 |
|----------|------------|------|
| `/` | `index.html` | 서비스 소개 홈 |
| `/login` | `login.html` | 일반 사용자 로그인 |
| `/signup` | `signup.html` | 회원가입 (이메일 인증 포함) |
| `/admin-login` | `admin-login.html` | 관리자 전용 로그인 |
| `/admin-dashboard` | `admin-dashboard.html` | 가입 승인 및 침해사고 알림 발송 패널 |
| `/admin-invitations` | `admin-invitations.html` | 관리자 초대 토큰 발급 |
| `/security` | `security.html` | 보안 정책 문서 |
| `/terms` | `terms.html` | 이용약관 |
| `/privacy` | `privacy.html` | 개인정보처리방침 |
| `/license` | `license.html` | GNU GPL 3.0 라이선스 전문 |
| `/open-license` | `open-license.html` | 오픈소스 & 아키텍처 소개 |
| `/my` | `my.html` | 마이페이지 — 계정 정보, 스트리머 전환 |
| `/songbook/manage` | `songbook/manage.html` | 스트리머 노래책 관리 |
| `/songbook/{chzzkId}` | `songbook/viewer.html` | 시청자 노래책 공개 뷰어 |
| `/form` | `form/submit.html` | 폼 응답 제출 (`?id={uuid}` 쿼리 필요) |
| `/form/create` | `form/create.html` | 폼 생성 (로그인 계정 필요) |
| `/form/manage` | `form/manage.html` | 내 폼 목록 관리 |

공통 헤더/푸터는 `templates/fragments/header.html`, `templates/fragments/footer.html`.

클라이언트 측 JS는 `static/js/app.js` — 순수 fetch 기반 AJAX 핸들러 및 SVG 테마 토글만 담당한다. SPA 라우터 없음.

---

## REST API

### 인증 (`/api/v1/auth`)

| 메서드 | 경로 | 인증 | 설명 |
|--------|------|------|------|
| POST | `/signup` | Public | 회원가입 (이메일 인증 코드 필요) |
| POST | `/login` | Public | 로그인 → Access/Refresh Token 발급 (HttpOnly 쿠키) |
| POST | `/refresh` | Public | Access Token 갱신 (RTR, 쿠키 자동 갱신) |
| POST | `/logout` | Public | Refresh Token 폐기 및 쿠키 삭제 |
| DELETE | `/me` | Authenticated | 회원 탈퇴 (비밀번호 확인, 30일 유예 후 완전 삭제) |
| POST | `/verify-email/request` | Public | 이메일 인증 코드 발송 요청 |

**SignupRequest**:
```json
{
  "email": "user@example.com",
  "password": "SecurePass12!",
  "displayName": "홍길동",
  "verificationCode": "123456"
}
```
비밀번호 규칙: 12자 이상, 대문자/소문자/숫자/특수문자 모두 포함

**로그인 응답**: 토큰은 JS 접근 불가 `HttpOnly; Secure; SameSite=Strict` 쿠키로만 전달. 응답 JSON 바디(`data`)에는 raw 토큰이 포함되지 않는다.

```json
{
  "success": true,
  "data": {
    "userId": "user@example.com",
    "role": "ROLE_USER",
    "tokenType": "Bearer",
    "expiresIn": 900
  }
}
```

> **주의**: `userId`는 이메일 주소 그 자체이다. UUID 사용 안 함.
> `accessToken` / `refreshToken`은 바디에 포함되지 않는다 — HttpOnly 쿠키로만 전달.

---

### 프로필 (`/api/v1/profile`)

| 메서드 | 경로 | 인증 | 설명 |
|--------|------|------|------|
| POST | `/become-streamer` | Authenticated | 치지직 채널 URL 등록 + 역할을 `ROLE_STREAMER`로 승격 |

**BecomeStreamerRequest**:
```json
{ "chzzkChannelUrl": "https://chzzk.naver.com/<32자 hex>" }
```

성공 시 기존 refresh token을 전부 파기하고 새 access/refresh token을 발급한다. 응답 쿠키가 갱신된다.

---

### 노래책 (`/api/v1/songbook`)

#### 공개 (인증 불필요)

| 메서드 | 경로 | 설명 |
|--------|------|------|
| GET | `/{chzzkId}/queue` | 큐 전체 목록 조회 |
| GET | `/{chzzkId}/session` | 신청 받는 중 여부 확인 |
| POST | `/{chzzkId}/request` | 곡 신청 (Rate-limit: IP당 5회 burst, 1/sec 리필) |
| GET | `/search/spotify?q=검색어` | Spotify 곡 검색 (최대 10건) |

**SongRequestDto** (`/{chzzkId}/request`):
```json
{
  "title": "제목",
  "artist": "아티스트",
  "spotifyId": "optional",
  "spotifyUrl": "optional",
  "coverUrl": "optional",
  "album": "optional",
  "requesterName": "익명 신청자 이름"
}
```

#### 스트리머 전용 (`ROLE_STREAMER` 필요)

| 메서드 | 경로 | 설명 |
|--------|------|------|
| POST | `/session/start` | 신청 받기 시작 (치지직 채팅 연결) |
| POST | `/session/stop` | 신청 받기 중지 |
| GET | `/queue` | 내 큐 전체 조회 |
| POST | `/queue/songs` | 곡 수동 추가 (Spotify 선택 또는 직접 입력) |
| PATCH | `/queue/songs/{id}/status` | 상태 변경 (`PENDING`/`APPROVED`/`PLAYING`/`PLAYED`/`REJECTED`) |
| PATCH | `/queue/songs/{id}/position` | 순서 변경 (`{ "position": N }`) |
| PATCH | `/queue/songs/{id}/memo` | 메모 수정 (`{ "memo": "..." }`) |
| DELETE | `/queue/songs/{id}` | 큐에서 삭제 |

#### WebSocket

```
ws://host/ws/songbook?chzzkId={chzzkId}
```

연결 시 `chzzkId`로 구독 그룹에 합류. 서버가 아래 이벤트를 JSON 문자열로 푸시한다:

| 이벤트 | 설명 |
|--------|------|
| `QUEUE_UPDATE` | 큐 전체 목록 갱신 |
| `SONG_DELETED` | 특정 곡 삭제됨 (`{ "type": "SONG_DELETED", "id": "..." }`) |
| `SESSION_STARTED` | 신청 받기 시작됨 |
| `SESSION_STOPPED` | 신청 받기 중지됨 |

---

### 폼 (`/api/v1/forms`)

#### 공개 (인증 불필요)

| 메서드 | 경로 | 설명 |
|--------|------|------|
| GET | `/{id}` | 폼 정의 조회 (필드 목록 포함) |
| POST | `/{id}/submit` | 폼 응답 제출 (익명 가능, IP당 3회 burst, 1/sec 리필) |

**FormSubmitRequest**:
```json
{
  "nickname": "시청자닉네임 (선택)",
  "email": "viewer@example.com (선택)",
  "answers": [
    { "fieldId": "uuid", "answer": "텍스트 답변" },
    { "fieldId": "uuid", "answer": "[\"옵션A\",\"옵션B\"]" }
  ]
}
```
- MULTIPLE_CHOICE 답변은 `JSON.stringify(string[])` 형식
- 이메일은 AES-256-GCM 암호화 + HMAC-SHA256 인덱스로 저장 — 원문 반환 불가

#### 인증 필요 (ROLE_USER 이상)

| 메서드 | 경로 | 설명 |
|--------|------|------|
| GET | `/` | 내 폼 목록 조회 (응답 수 포함) |
| POST | `/` | 폼 생성 → 201 Created |
| PUT | `/{id}` | 폼 수정 (소유자만) — 기존 필드 전체 교체 |
| PATCH | `/{id}/status` | 마감/재개 토글 `{ "isClosed": true }` |
| DELETE | `/{id}` | 폼 삭제 (소유자만) — 응답 cascade 삭제 |
| GET | `/{id}/submissions` | 응답 목록 조회 (소유자만) |
| GET | `/{id}/submissions/export` | 응답 CSV 다운로드 (소유자만, UTF-8 BOM) |

**FormCreateRequest**:
```json
{
  "title": "폼 제목",
  "description": "설명 (선택)",
  "license": "CC_BY_SA",
  "collectNickname": true,
  "collectEmail": false,
  "fields": [
    { "label": "좋아하는 장르", "type": "SINGLE_CHOICE", "required": true, "options": ["팝","록","재즈"] },
    { "label": "기타 의견", "type": "LONG_TEXT", "required": false }
  ]
}
```

**CCL 라이선스 값**: `CC0`, `CC_BY`, `CC_BY_SA`, `CC_BY_NC`, `CC_BY_NC_SA`, `CC_BY_ND`, `CC_BY_NC_ND`

**필드 타입**: `SHORT_TEXT`, `LONG_TEXT`, `SINGLE_CHOICE`, `MULTIPLE_CHOICE`

---

### 관리자 (`/api/v1/admin`)

| 메서드 | 경로 | 권한 | 설명 |
|--------|------|------|------|
| POST | `/register` | Public (초대 토큰 필요) | 초대 토큰으로 관리자 계정 생성 |
| GET | `/users/pending` | ROLE_ADMIN 이상 | 승인 대기 중인 사용자 목록 조회 |
| PATCH | `/users/{userId}/approve` | ROLE_SUPER_ADMIN | 가입 승인 처리 |
| POST | `/invitations` | ROLE_SUPER_ADMIN | 신규 관리자 초대 토큰 발급 |
| POST | `/breach-notification` | ROLE_ADMIN 이상 | ISMS-P 침해사고 전체 사용자 비상 알림 발송 |

---

## db 모듈 호출

`jsonParams` 헬퍼로 파라미터 맵을 구성하고 `UdsClient`로 전송한다.

```kotlin
@Service
class SomeService(private val udsClient: UdsClient) {

    fun findUser(emailHash: String): Map<String, JsonElement>? {
        val response = udsClient.send(
            DbRequest("FindUserByEmailHash", jsonParams("emailHash" to emailHash))
        )
        return when (response) {
            is DbResponse.Rows -> response.rows.firstOrNull()
            is DbResponse.Failure -> throw RuntimeException(response.message)
            else -> null
        }
    }
}
```

Row에서 값 추출:

```kotlin
val id    = row.getString("id")          // 없으면 RuntimeException
val name  = row.getStringOrNull("name")  // 없으면 null
val count = row.getInt("failed_attempts")
```

사용 가능한 operation 목록은 `db/src/main/resources/ops.json` 및 `db/README.md` 참고.

---

## IPC 설정 (IpcConfig)

`UdsClient` Bean은 `IpcConfig`가 자동으로 등록한다. 별도 설정 불필요.

---

## HTTP 감사 로그 (AccessAuditFilter)

모든 HTTP 요청/응답을 `logs/audit.log`에 JSON Lines 형식으로 기록한다.

### 로그 파일 위치

기본: `logs/audit.log` — 환경변수 `AUDIT_LOG_PATH`로 디렉터리 변경 가능.
매일 자동 롤링(`audit.YYYY-MM-DD.log`), 30일 보관, 최대 2GB.

### 로그 한 줄 예시

```json
{"timestamp":"2026-07-29T12:34:56.789Z","requestId":"a1b2c3d4e5f6a7b8","method":"POST","path":"/api/v1/auth/login","query":"","clientIp":"127.0.0.1","userAgent":"curl/7.79.1","userId":null,"requestBody":"{\"email\":\"user@example.com\",\"password\":\"***\"}","responseStatus":200,"responseBody":"{\"success\":true,\"data\":{\"userId\":\"user@example.com\",\"role\":\"ROLE_USER\"}}","durationMs":145}
```

### 기록 항목

| 필드 | 설명 |
|------|------|
| `timestamp` | ISO-8601 UTC |
| `requestId` | 요청별 고유 ID (응답 헤더 `X-Request-Id`에도 포함) |
| `method` / `path` / `query` | HTTP 메서드, 경로, 쿼리 스트링 |
| `clientIp` | X-Real-IP → X-Forwarded-For → remoteAddr 순 |
| `userAgent` | User-Agent 헤더 |
| `userId` | JWT 인증된 사용자 이메일 (비인증 요청은 null) |
| `requestBody` | 최대 4096자. JSON/text만 기록; 바이너리는 `[binary: N bytes]` |
| `responseStatus` | HTTP 상태 코드 |
| `responseBody` | 최대 4096자. JSON/text만 기록 |
| `durationMs` | 처리 소요 시간 (ms) |

`password`, `refreshToken`, `accessToken`, `invitationToken`, `token` 필드 값은 자동으로 `***`로 마스킹된다.

---

## 보안 아키텍처

| 항목 | 구현 |
|------|------|
| Access Token | RS256 JWT 15분, `RsaJwtProvider`, **HttpOnly 쿠키 전달** |
| Refresh Token | SHA-256 해시 인메모리 저장, RTR 패턴, **HttpOnly 쿠키 전달** |
| 쿠키 보안 | `HttpOnly`, `Secure`, `SameSite=Strict` 세션 탈취 방어 |
| 이메일/이름 암호화 | AES-256-GCM, `AesGcmCipher` |
| 이메일 검색 인덱스 | HMAC-SHA256, `HmacSigner` |
| 비밀번호 | BCrypt cost=12, `PasswordHasher` |
| 브루트포스 방어 | 로그인: 5회 실패 → 30분 잠금 / OTP: 5회 실패 → 코드 무효화 + 재발급 요구 |
| 타이밍 공격 방지 | 사용자 없어도 dummy BCrypt 수행 |
| 관리자 토큰 IP 바인딩 | JWT `ip` claim, 요청마다 검증 |
| 감사 로그 | 비동기 VirtualThread, 실패해도 메인 플로우 무영향 |
| 사용자 ID | 이메일 주소를 PK로 사용 (UUID 미사용) |
| 노래 신청 Rate Limit | IP당 5회 burst, 초당 1회 리필 (`RateLimiter` — lock-free token bucket) |
| CSP | `img-src 'self' data: https://i.scdn.co` (Spotify 앨범 커버 허용) |
| HSTS | `max-age=31536000; includeSubDomains; preload` (1년) |
| X-Frame-Options | `DENY` — 클릭재킹 방어 |
| X-Content-Type-Options | `nosniff` — MIME 스니핑 방어 |
| Referrer-Policy | `strict-origin-when-cross-origin` |
| OTP 이메일 Rate Limit | IP당 `loginRateLimiter` 적용 (`otp-req:{ip}` 버킷) |
| 폼 제출 Rate Limit | IP당 3회 burst, 1/sec 리필 |
| CSV Injection 방어 | `=`, `+`, `-`, `@`, `%`, TAB 접두사 셀에 `'` 추가 |
| XSS (Toast/Alert) | DOM API (`textContent`) 사용, `innerHTML`에 사용자 입력 금지 |
| POST 최대 크기 | 1MB (`server.tomcat.max-http-form-post-size`) |

자세한 API는 `core/README.md` 참고.

---

## 노래책 — 역할 시스템

| 역할 | 설명 |
|------|------|
| `ROLE_USER` | 기본 역할. 가입 즉시 부여. 큐 조회 및 곡 신청 가능. |
| `ROLE_STREAMER` | `/my`에서 치지직 채널 URL 등록 후 승격. 세션 관리 및 큐 관리 가능. |
| `ROLE_ADMIN` / `ROLE_SUPER_ADMIN` | 관리자. 기존 역할 체계 유지. |

스트리머 전환 시 `chzzk_channel_id`(32자 hex, 공개 정보)가 평문으로 저장된다. 전체 Chzzk URL은 AES-256-GCM으로 암호화 저장.

---

## 노래책 — 치지직 채팅 연동 (ChzzkSessionManager)

`ChzzkSessionManager`는 세션 시작 시 Virtual Thread에서 치지직 채팅 WebSocket에 연결하고 `!신청곡 [제목]` 패턴을 감지해 큐에 자동 추가한다.

**현재 상태**: chzzk4j 라이브러리 JitPack 빌드 대기 중. `ChzzkSessionManager.connectToChzzk()`에 상세 TODO 주석으로 구현 계획이 작성되어 있으며 스텁으로 동작한다.

의존성 활성화 방법:
1. https://jitpack.io/#R2turnTrue/chzzk4j 에서 빌드 트리거
2. `web/build.gradle.kts`의 chzzk4j 주석 해제
3. `ChzzkSessionManager.connectToChzzk()`의 TODO 블록을 실제 API 호출로 교체
