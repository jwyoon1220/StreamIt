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

자세한 API는 `core/README.md` 참고.
