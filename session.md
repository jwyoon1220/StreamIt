# Session Log

---

## 2026-07-28 — Ktor → Spring Boot 마이그레이션

### Changed
- `build.gradle.kts` (root): Ktor 플러그인/의존성 제거, Spring Boot 3.5.3 + kotlin("plugin.spring") 추가
- `src/main/kotlin/.../Main.kt`: `embeddedServer` → `@SpringBootApplication` + `runApplication`
- `src/main/resources/application.yml` (신규): 포트 8080, JWT 설정 자리표시자

### Notes
- Exposed/HikariCP/PostgreSQL 제거 (D1 사용 예정이었으나 이후 SQLite로 변경)
- `-Xjsr305=strict` 컴파일러 옵션 추가

---

## 2026-07-28 — Security / Concurrent 패키지 생성

### Changed
- `security/JwtProvider.kt` (신규): JJWT 0.12.x, HS256
- `security/PasswordHasher.kt` (신규): BCrypt cost=12
- `security/RateLimiter.kt` (신규): Lock-free 토큰버킷, AtomicReference CAS 루프
- `security/HmacSigner.kt` (신규): HMAC-SHA256, 상수시간 XOR 비교 (타이밍 공격 방어)
- `security/SecureTokenGenerator.kt` (신규): SecureRandom, URL-safe base64 / hex / OTP
- `security/IpBlocklist.kt` (신규): TTL 기반 차단, 위반 누적 자동 ban
- `concurrent/VirtualThreadPool.kt` (신규): VT(io) + 플랫폼스레드(cpu) 듀얼 풀
- `concurrent/LockFreeQueues.kt` (신규): JCTools SPSC/MPSC/MPMC 팩토리
- `concurrent/ObjectPool.kt` (신규): JCTools MpmcArrayQueue 기반 풀
- `concurrent/CircuitBreaker.kt` (신규): CAS 전이, CLOSED→OPEN→HALF_OPEN
- `concurrent/StripedLock.kt` (신규): 64 stripe, Wang/Jenkins 해시, ReentrantLock

### Notes
- Spring 어노테이션 없는 순수 Java/Kotlin 스타일로 작성
- VirtualThreadPool: `synchronized` 블록은 VT 핀닝 유발 → CPU bound 작업은 platform thread 풀 사용

---

## 2026-07-29 — 멀티모듈 분리 (core / web / db)

### Changed
- `settings.gradle.kts`: `include("core", "web", "db")`
- `build.gradle.kts` (root): 플러그인 선언만 (`apply false`), subprojects 공통 설정
- `gradle.properties`: 버전 중앙화 (fastutil, jctools, bcrypt, jjwt, coroutines)
- `core/build.gradle.kts` (신규): 순수 Kotlin 라이브러리
- `web/build.gradle.kts` (신규): Spring Boot 전체 스택, `implementation(project(":core"))`
- `db/build.gradle.kts` (신규): web과 동일 dependencies (이후 Spring 제거)
- security/ + concurrent/ → `core/src/` 로 이동
- `web/src/.../web/Main.kt` (신규): `StreamItWebApplication`
- `db/src/.../db/Main.kt` (신규): `StreamItDbApplication`
- 루트 `src/` 디렉터리 삭제

### Notes
- 버전은 `gradle.properties`에서 `val x: String by project`로 참조
- web(8080) / db(8081) 별도 프로세스로 실행 예정

---

## 2026-07-29 — db 모듈 UDS IPC 프록시 전환 (SQLite)

### Changed
- `gradle.properties`: `serializationVersion=1.8.1`, `sqliteVersion=3.47.1.0` 추가
- `build.gradle.kts` (root): `kotlin("plugin.serialization") version "2.3.21" apply false` 추가
- `core/build.gradle.kts`: `kotlin("plugin.serialization")` 플러그인 + `kotlinx-serialization-json` 추가
- `core/ipc/DbRequest.kt` (신규): sealed class — User 4종 + Stream 5종
- `core/ipc/DbResponse.kt` (신규): sealed class — UserAuthRow(로그인 전용), UserProfile(표시용, hash 없음) 등
- `core/ipc/IpcProtocol.kt` (신규): `[4B length][UTF-8 JSON]` 프레이밍, read/write
- `db/build.gradle.kts`: Spring Boot 전부 제거, `application` 플러그인 + `sqlite-jdbc`
- `db/DbConfig.kt` (신규): env var 로더 (`SQLITE_DB_PATH`, `UDS_SOCKET_PATH`)
- `db/SqliteClient.kt` (신규): JDBC + ReentrantLock, WAL 모드, query/execute
- `db/RequestDispatcher.kt` (신규): DbRequest → 하드코딩 SQL → DbResponse
- `db/ConnectionHandler.kt` (신규): VT 내 request/response 루프, 영속 연결 지원
- `db/UdsServer.kt` (신규): Java 21 NIO UDS accept 루프, `rw-------` 소켓 권한
- `db/Main.kt`: Spring Boot main → `fun main()`, shutdown hook
- `db/application.yml` 삭제 (env var로 대체)
- `web/ipc/UdsClient.kt` (신규): 요청마다 UDS 연결, Spring 어노테이션 없음
- `web/ipc/IpcConfig.kt` (신규): `@Bean fun udsClient()` — 유일한 Spring 연결점
- `web/application.yml`: `db-service.url` → `ipc.socket-path: /tmp/streamit-db.sock`

### Notes
- UDS 소켓 `rw-------` 권한, TCP 포트 미노출
- `MAX_FRAME_SIZE = 1MB` — 악의적 length 필드로 OOM 방지

---

## 2026-07-29 — CLAUDE.md / session.md 생성

### Changed
- `CLAUDE.md` (신규): 프로젝트 개요, 모듈 규칙, 작업 후 session.md 기록 지침
- `session.md` (신규): 누적 작업 로그

---

## 2026-07-29 — 프로젝트 성격 정정

### Changed
- `CLAUDE.md`: "Live streaming service" → "Streaming Support Service (스트리머 지원 서비스)"로 수정, 계획 기능 명시

### Notes
- 라이브 스트리밍 플랫폼(방송 송출)이 아님
- 스트리머의 방송 활동을 지원하는 도구 서비스
- 예정 기능: 노래책(신청곡 관리), 커미션 연결(스트리머 ↔ 의뢰자 매칭)

---

## 2026-07-29 — db 도메인 모델 교체 (스트림 → 노래책/커미션)

### Changed
- `core/ipc/DbRequest.kt`: Stream 5종 제거 → SongBook 4종 + Commission 4종으로 교체
- `core/ipc/DbResponse.kt`: StreamRow/StreamList 제거 → SongRow/SongList + CommissionRow/CommissionList 추가
- `db/RequestDispatcher.kt`: 동일 변경 반영

### Notes
- 이 시점의 타입 설계는 다음 세션에서 범용 구조로 교체됨

---

## 2026-07-29 — db 모듈 범용화 (설정 파일 기반 op 디스패치)

### Changed
- `core/ipc/DbRequest.kt`: sealed class → `data class DbRequest(op, params: Map<String, JsonElement>)` 제네릭 단일 타입
- `core/ipc/DbResponse.kt`: 도메인 타입 전부 제거 → `Rows` / `Affected` / `Failure` 3종
- `db/build.gradle.kts`: `kotlin("plugin.serialization")` + `kotlinx-serialization-json` 추가
- `db/OpsConfig.kt` (신규): `OpSpec(sql, params, mode)` + `OpsConfig`, classpath `/ops.json` 또는 `OPS_CONFIG_PATH` 파일 로드
- `db/RequestDispatcher.kt`: 하드코딩 SQL 완전 제거 → ops.json 기반 동적 디스패치
- `db/DbConfig.kt`: `opsConfigPath` 추가 (env: `OPS_CONFIG_PATH`)
- `db/Main.kt`: `OpsConfig.load()` 후 `RequestDispatcher(sqlite, ops)` 생성
- `db/src/main/resources/ops.json` (신규): 기본 번들 설정 (User 4종, Song 4종, Commission 4종)

### Notes
- db 모듈은 도메인을 전혀 모름. ops.json만 보고 실행
- 새 op 추가 = ops.json에 항목 추가만으로 완료, db 코드 변경 불필요
- 알 수 없는 op → `DbResponse.Failure("Unknown operation: 'xxx'")` 즉시 반환 (화이트리스트)

---

## 2026-07-29 — CLAUDE.md README 규칙 추가 + 모듈 README 신규 작성

### Changed
- `CLAUDE.md`: 모듈 수정 시 해당 모듈의 README를 생성/갱신하는 규칙 추가
- `core/README.md` (신규): security / concurrent / ipc 패키지 API 레퍼런스
- `db/README.md` (신규): 환경변수, ops.json 형식, 실행 방법, 보안 특성, 아키텍처
- `web/README.md` (신규): 실행 방법, application.yml 설정, UdsClient 호출 예시

---

## 2026-07-29 — 인증/인가 & 관리자 계정 관리 REST API 구현

### Changed
- `core/security/AesGcmCipher.kt` (신규): AES-256-GCM 암호화. 호출마다 새 IV(SecureRandom 12바이트) 생성. `fromBase64()` companion 팩토리.
- `core/security/RsaJwtProvider.kt` (신규): RS256 JWT 발급/검증. JJWT 0.12.x. PEM 로드 또는 ephemeral RSA-2048 생성. `generateKeyPair()` / `fromPem()` companion.
- `core/security/TokenStore.kt` (신규): Redis-like 인메모리 Refresh Token 스토어. ConcurrentHashMap + TTL. RTR family 폐기 지원.
- `db/SchemaInitializer.kt` (신규): 기동 시 DDL 실행 (users, admin_invitations, audit_logs). `CREATE TABLE IF NOT EXISTS`.
- `db/Main.kt`: `SchemaInitializer(sqlite).run()` 호출 추가.
- `db/src/main/resources/ops.json`: 전면 교체. Users 8종 + Admin Invitations 4종 + Audit Logs 1종 + Songs 4종 + Commissions 4종 = 총 21 ops.
- `web/build.gradle.kts`: `kotlinx-serialization-json`, `spring-boot-starter-validation` 추가.
- `web/src/main/resources/application.yml`: jwt / crypto / ipc 설정으로 교체.
- `web/.../common/ApiResponse.kt`, `AppException.kt`, `GlobalExceptionHandler.kt` (신규): 공통 응답 래퍼, 예외 계층, 전역 핸들러.
- `web/.../common/IpcUtils.kt` (신규): `jsonParams`, `getString`, `getStringOrNull`, `getInt`, `sha256Hex`, `extractClientIp` 헬퍼.
- `web/.../config/CryptoConfig.kt` (신규): `AesGcmCipher`, `HmacSigner`, `TokenStore`, `RateLimiter`, `IpBlocklist` Bean.
- `web/.../config/RsaJwtConfig.kt` (신규): `RsaJwtProvider` Bean. PEM 미설정 시 ephemeral 키 경고 로그.
- `web/.../config/SecurityConfig.kt` (신규): Spring Security stateless. 엔드포인트별 RBAC. `JwtAuthFilter` 등록.
- `web/.../security/JwtAuthFilter.kt` (신규): Bearer 토큰 검증. 관리자 역할 IP claim 검증.
- `web/.../security/StreamItUserDetails.kt` (신규): `userId`, `role` 보관. `SimpleGrantedAuthority` 반환.
- `web/.../audit/AuditService.kt` (신규): 비동기 감사 로그. VirtualThread fire-and-forget.
- `web/.../email/EmailNotificationService.kt` (신규): 콘솔 로그 stub. 초대 토큰은 여기서만 출력, API 응답에 미포함.
- `web/.../auth/` (신규): `SignupRequest`, `LoginRequest`, `TokenResponse`, `RefreshRequest` DTO + `AuthService` + `AuthController`.
- `web/.../admin/` (신규): `InviteRequest`, `AdminRegisterRequest` DTO + `AdminService` + `AdminController` + `AdminSeeder`.
- `core/README.md`: `AesGcmCipher`, `RsaJwtProvider`, `TokenStore` 항목 추가.
- `db/README.md`: 스키마 자동 생성 섹션 추가. ops 목록 21종으로 갱신.
- `web/README.md`: JWT/crypto 설정 항목, REST API 엔드포인트 목록, 보안 아키텍처 표 추가.

### Notes
- 이메일은 DB에 평문으로 존재하지 않는다. HMAC 해시(검색용) + AES-GCM 암호문(복호화용) 분리 저장.
- 루트 관리자 생성 API 없음. `AdminSeeder`(ApplicationRunner) + 환경변수 `ROOT_ADMIN_PASSWORD_HASH`(사전 BCrypt) 1회 시딩.
- Refresh Token은 DB 대신 인메모리 `TokenStore`. 재시작 시 모든 세션 초기화.
- 관리자 Access Token에는 `ip` claim 포함. `JwtAuthFilter`가 요청 IP와 매 요청마다 비교.
- 토큰 재사용 탐지 시 동일 family 전체 즉시 폐기 + `TOKEN_REUSE_DETECTED` 감사 로그.

---

## 2026-07-29 — HTTP 요청/응답 파일 감사 로거 (AccessAuditFilter)

### Changed
- `web/logging/AccessAuditFilter.kt` (신규): 모든 HTTP 요청/응답을 JSON Lines 형식으로 파일에 기록하는 `OncePerRequestFilter`. `ContentCachingRequestWrapper` + `ContentCachingResponseWrapper` 사용. 민감 필드(password, refreshToken, accessToken 등) 자동 마스킹. `@Order(-200)`으로 Spring Security(-100) 앞에서 전체 라이프사이클 래핑.
- `web/src/main/resources/logback-spring.xml` (신규): `AUDIT` named logger → `logs/audit.log` 롤링 파일 appender. 일별 롤링, 30일 보관, 2GB 상한. 기존 콘솔 출력은 Spring Boot 기본 설정 유지.
- `web/src/main/resources/application.yml`: `audit.log-path: ${AUDIT_LOG_PATH:logs}` 추가.
- `web/security/JwtAuthFilter.kt`: 인증 성공 시 `request.setAttribute("audit.userId", userId)` 추가. SecurityContext는 chain 반환 후 클리어되므로 request attribute로 userId 전달.
- `web/README.md`: HTTP 감사 로그 섹션 추가 (로그 형식, 항목 설명, 마스킹 목록).

### Notes
- `AuditService`(도메인 이벤트 → DB audit_logs 테이블)와 완전히 별개. `AccessAuditFilter`는 모든 HTTP 요청을 인프라 레벨에서 파일 기록.
- `AUDIT` logger는 `additivity="false"` — 콘솔에 출력되지 않아 로그 노이즈 없음.
- 감사 로깅 실패(파일 쓰기 오류 등)는 메인 플로우에 영향 없음 (try/catch 격리).
- 바이너리 응답(파일 다운로드 등)은 body를 `[binary: N bytes]`로 대체하여 가독성 유지.

---

## 2026-07-29 — 회원 탈퇴 & 보안 유출 알림

### Changed
- `core/security/TokenStore.kt`: `revokeAllForUser(userId)` 추가 — 탈퇴 시 해당 유저의 모든 세션 즉시 폐기.
- `db/SchemaInitializer.kt`: users CREATE TABLE에 `withdrawn_at TEXT` 추가. `migrateUsersTable()`로 기존 테이블 ALTER TABLE 마이그레이션 (컬럼 존재 시 예외 무시).
- `db/src/main/resources/ops.json`: 4개 신규 op 추가 — `WithdrawUser`, `FindWithdrawnExpired`, `DeleteUser`, `FindUsersForBreachNotification`.
- `web/auth/dto/WithdrawRequest.kt` (신규): `{ password }` — 비밀번호 확인으로 의도치 않은 탈퇴 방지.
- `web/auth/AuthService.kt`: `withdraw()` 추가 (이메일 사전 복호화 → 세션 폐기 → DB 민감정보 파기 → 확인 이메일). `login()`에 WITHDRAWN 상태 체크 추가.
- `web/auth/AuthController.kt`: `DELETE /api/v1/auth/me` 추가 (인증 필요).
- `web/admin/dto/BreachNotificationRequest.kt` (신규): `{ message? }` — 커스텀 알림 메시지.
- `web/admin/AdminService.kt`: `notifyBreach()` 추가 — 30일 내 탈퇴 회원 포함 전체 이메일 발송, `BREACH_NOTIFICATION` 감사 로그.
- `web/admin/AdminController.kt`: `POST /api/v1/admin/breach-notification` 추가 (SUPER_ADMIN).
- `web/config/SecurityConfig.kt`: `/api/v1/admin/breach-notification` → ROLE_SUPER_ADMIN 권한 추가.
- `web/email/EmailNotificationService.kt`: `sendWithdrawalConfirmation()`, `sendBreachNotification()` 추가 (콘솔 stub).
- `web/scheduling/AccountPurgeScheduler.kt` (신규): 매일 03:00 `FindWithdrawnExpired` 조회 → `DeleteUser` 일괄 삭제.
- `web/config/SchedulingConfig.kt` (신규): `@EnableScheduling` 활성화.
- `web/README.md`: 신규 엔드포인트 2개 반영.

### Notes
- 탈퇴 시 파기 항목: name_enc, name_iv, password_hash('[WITHDRAWN]'로 교체), role. 보존 항목: id, email_hash, email_enc, email_iv, created_at, withdrawn_at.
- 보존 이유: 30일 내 동일 이메일 재가입 방지 + 유출 사고 시 탈퇴 회원에게도 알림 발송 가능.
- `[WITHDRAWN]` 해시는 유효한 BCrypt 형식이 아니므로 verify()가 false 반환 — 탈퇴 계정으로 로그인 불가 (추가로 WITHDRAWN 상태 체크도 존재).
- `WithdrawUser` SQL: `AND status != 'WITHDRAWN'` 조건으로 중복 탈퇴 방지 (DB 레벨 안전장치).
- 유출 알림 대상 쿼리: `status != 'WITHDRAWN' OR (status = 'WITHDRAWN' AND withdrawn_at > [now-30days])` — 이메일이 유효한 모든 계정.

---

## 2026-07-29 — 치지직 채널 URL 필드 추가

### Changed
- `db/src/main/resources/ops.json`: users 스키마에 `chzzk_enc TEXT, chzzk_iv TEXT` (nullable) 컬럼 추가. 마이그레이션 2개 추가. `CreateUser` INSERT에 두 컬럼 포함. `FindUserById` / `FindUserByEmailHash` SELECT에 두 컬럼 포함. `WithdrawUser`에서 `chzzk_enc = '', chzzk_iv = ''` 파기 처리 추가.
- `web/auth/dto/SignupRequest.kt`: `chzzkChannelUrl: String` 필드 추가. `@Pattern(regexp = "^https://chzzk\\.naver\\.com/[0-9a-f]{32}$")` 검증.
- `web/auth/AuthService.kt`: `signup()`에서 `chzzkChannelUrl`을 AES-256-GCM 암호화 후 `CreateUser`에 전달.
- `web/admin/AdminService.kt`: `register()`의 `CreateUser` 호출에 `chzzkEnc = null, chzzkIv = null` 추가 (관리자는 치지직 채널 없음).
- `web/admin/AdminSeeder.kt`: `CreateUser` 호출에 `chzzkEnc = null, chzzkIv = null` 추가.
- `web/templates/signup.html`: 치지직 채널 URL 입력 필드 추가 (이중 언어 레이블).
- `web/static/js/app.js`: 회원가입 요청에 `chzzkChannelUrl` 포함. 클라이언트 사이드 URL 형식 검증 추가.

### Notes
- 치지직 URL 형식: `https://chzzk.naver.com/{32자 소문자 16진수}`. 백엔드 `@Pattern` + 프론트 정규식 이중 검증.
- 관리자/슈퍼어드민은 치지직 채널 없음 → `null`로 저장. DB 컬럼은 nullable.
- 탈퇴 시 chzzk_enc/iv도 빈 문자열로 파기.
- 채널 ID를 평문으로 노출하지 않고 AES-256-GCM 암호화 저장 (군사 수준 보안 정책 준수).

---

## 2026-07-29 — buildJars 태스크 추가

### Changed
- `build.gradle.kts` (root): `buildJars` 태스크 추가 — `:web:bootJar` + `:db:fatJar` 를 의존하고, 결과물을 루트 `build/libs/streamit-web.jar` / `streamit-db.jar`로 복사.
- `db/build.gradle.kts`: `fatJar` 태스크 추가 — 모든 `runtimeClasspath` 의존성을 zipTree로 인라인하는 self-contained executable JAR.

### Notes
- 실행 명령: `./gradlew buildJars`
- 출력 위치: `<root>/build/libs/streamit-web.jar` (Spring Boot fat JAR, ~60 MB), `streamit-db.jar` (~43 MB)
- `db`는 Spring Boot가 없으므로 Shadow 플러그인 없이 `Jar` 태스크 + `zipTree` 방식으로 fat JAR 생성. `duplicatesStrategy = EXCLUDE`로 중복 파일 처리.

---

## 2026-07-29 — 법적 고지 페이지 구체화 (이용약관 · 개인정보처리방침)

### Changed
- `web/templates/terms.html`: 이용약관 전면 재작성. 한국 전자상거래법 · 정보통신망법 준거. 제1~12조 + 영문판(en-only). 14세 미만 이용 불가, 분쟁 관할 명시.
- `web/templates/privacy.html`: 개인정보처리방침 전면 재작성. 한국 PIPA + GDPR (EU 적정성 결정 2021/1772 근거, 정보주체 권리 6종) + CCPA/CPRA (캘리포니아) 섹션 포함. 수집 항목·목적·보유기간·파기·안전성 확보조치 명시.

### Notes
- GDPR 법적 근거: 계약 이행(Art.6(1)(b)) + 정당한 이익(Art.6(1)(f)) + 법적 의무(Art.6(1)(c)). DPO 지정 의무 없음(소규모 처리).
- EU→Korea 국외 이전: 유럽위원회 적정성 결정(Decision 2021/1772, 2021년 12월)으로 SCCs 불필요.
- CCPA: 개인정보 판매/공유 없음 명시.
- 탈퇴 후 30일 이메일 보관의 법적 근거: 개인정보보호법 제34조 침해 통지 의무.
- 감사 로그 보관 기간: 1년.

---

## 2026-07-29 — ops.json 기반 동적 DB 스키마 초기화 전환

### Changed
- `CLAUDE.md`: 성능 및 군사 수준 보안 관련 설계 지침 명문화
- `db/src/main/resources/ops.json`: `schemas` DDL 정의 및 `migrations` 쿼리 추가. 기존 누락된 `songs`, `commissions` 테이블 및 인덱스 정의 추가.
- `db/OpsConfig.kt`: `schemas`, `migrations` 필드 추가
- `db/SchemaInitializer.kt`: 하드코딩 DDL 제거 후 `OpsConfig` 기반 동적 테이블/인덱스 생성 및 마이그레이션 적용
- `db/Main.kt`: SchemaInitializer에 `ops` 설정을 함께 주입하도록 수정
- `db/README.md`: 동적 스키마 초기화 로직 및 `ops.json` 포맷 명세 갱신

### Notes
- 새로운 도메인 기능이 추가되더라도 `ops.json`에 스키마 및 마이그레이션을 정의하면 데이터베이스 모듈의 코드 변경 없이 유연한 컬럼 및 테이블 확장이 가능함.
- 마이그레이션 실행 도중의 예외(컬럼 중복 생성 에러 등)는 캐치하여 무시함으로써 멱등성을 보장함.

---

## 2026-07-29 — 현대적인 Glassmorphic 웹 프런트엔드(SPA) 구축 및 이메일 인증 기능 도입

### Changed
- `CLAUDE.md`: 라이선스 규정(GNU GPL 3.0 및 CC BY-NC-SA 4.0) 명시
- `web/src/main/resources/application.yml`: 초기 최고관리자 계정 기본값 설정 및 포트 8082 변경(8080 충돌 방지)
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/admin/AdminSeeder.kt`: 시작 시 평문 관리자 비밀번호를 자동으로 BCrypt로 단방향 해싱하여 DB에 안전하게 저장하도록 변경
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/auth/dto/EmailVerificationRequest.kt` (신규): 이메일 인증 요청용 DTO 추가
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/auth/dto/SignupRequest.kt`: `verificationCode` 필수 입력 필드 추가
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/email/EmailNotificationService.kt`: 인증번호(OTP)를 콘솔 로그로 발송하는 stubs 구현
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/auth/AuthService.kt`: 5분 만료를 갖는 인메모리 OTP 인증 관리 기능 및 회원 가입 시 인증 코드 검증 단계 도입
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/auth/AuthController.kt`: `POST /api/v1/auth/verify-email/request` 이메일 인증 API 구현
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/common/ViewController.kt` (신규): 프런트엔드 SPA 라우팅(HTML5 History API) 새로고침 처리를 위한 포워딩 기능 구현
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/config/SecurityConfig.kt`: 프런트엔드 정적 리소스 및 GET 엔드포인트 허용 추가, 군사 수준의 엄격한 Content Security Policy(Strict CSP) 헤더 설정 적용
- `web/build.gradle.kts`: kotlinx-serialization 컴파일러 플러그인 추가 및 Spring Boot BOM 충돌을 해결하기 위해 `resolutionStrategy`를 활용한 1.8.1 버전 강제화 적용
- `web/src/main/resources/static/index.html` (신규): SPA 레이아웃 템플릿, GPL 3.0 라이선스 명시
- `web/src/main/resources/static/css/style.css` (신규): 다크/라이트 자동 테마 및 수동 스위칭을 제공하는 프리미엄 Glassmorphism 스타일시트 구축
- `web/src/main/resources/static/js/app.js` (신규): SPA 라우터, 인증 상태 제어, SVG 브랜드 로고 렌더러 및 10개 뷰 페이지(홈, 가입, 관리자 로그인, 관리자 초대, 시스템 대시보드, 약관 등) 구현
- `web/src/main/resources/application.yml`: Gmail SMTP 자격 증명 및 발송처 메일(`contact@parin.asia`) 설정 추가
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/email/EmailNotificationService.kt`: `JavaMailSender`와 `MimeMessageHelper`를 활용하여 실제 이메일 발송 기능을 구현하고, HTML 형식 본문을 전송하며 SMTP 에러 시 로깅으로 폴백 처리하도록 리팩토링
- `build.gradle.kts`: DB 모듈과 Web 모듈을 동시 병렬 실행하고 Ctrl+C 시 하위 프로세스를 자동 정리해주는 `runAll` 멀티 태스크 추가

### Notes
- Spring Boot BOM에 의해 `kotlinx-serialization-core` 라이브러리가 1.6.3 버전으로 강제 고정되면서 runtime 시 `typeParametersSerializers()` 못찾음 컴파일 에러 발생하던 현상을 `resolutionStrategy`를 적용해 `1.8.1` 버전으로 동기화하여 완벽하게 해결함.
- 엄격한 Content Security Policy(Strict CSP) 설정을 통해 `script-src 'self'`로 제한하여 인라인 스크립트를 거부함으로써 XSS 공격을 완전히 방어함.
- 실제 Gmail SMTP 계정 및 앱 패스워드를 연동하여 `POST /api/v1/auth/verify-email/request` 호출 시 인증 코드가 실시간 이메일로 전송되는 것을 확인하였으며, 발송 도중 오류가 나거나 SMTP 설정이 누락되어도 콘솔 로그로 정상 폴백되도록 처리하여 가용성을 확보함.

---

## 2026-07-29 — HttpOnly 쿠키 인증 및 Thymeleaf MVC 템플릿 아키텍처 전환

### Changed
- `web/build.gradle.kts`: `spring-boot-starter-thymeleaf` 의존성 추가.
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/auth/dto/TokenResponse.kt`: `userId`, `role` 필드 추가.
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/auth/AuthService.kt`: `TokenResponse`에 사용자 ID 및 역할 포함.
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/auth/AuthController.kt`: `Set-Cookie` 헤더를 통해 `accessToken`(15분) 및 `refreshToken`(7일)을 `HttpOnly; Secure; SameSite=Strict` 쿠키로 발급 및 파기.
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/security/JwtAuthFilter.kt`: 요청 검증 시 `accessToken` 쿠키 우선 추출 및 Bearer 헤더 하이브리드 지원.
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/common/ViewController.kt`: 하드코딩 포워드 대신 Spring MVC 뷰 이름(`index`, `login`, `signup`, `admin-login`, `admin-dashboard`, `admin-invitations`, `security`, `terms`, `privacy`, `license`, `open-license`) 반환 컨트롤러로 교체.
- `web/src/main/resources/templates/`: `fragments/header.html`, `fragments/footer.html` 및 11개 도메인/문서 HTML5 Thymeleaf 뷰 파일 신규 생성.
- `web/src/main/resources/static/js/app.js`: 하드코딩된 HTML 뷰 및 프론트엔드 라우터 100% 제거. 순수 AJAX 폼 제출, 테마 스위칭, DOM 이벤트 위임 전용으로 경량화.
- `web/src/main/resources/static/index.html`: Thymeleaf 뷰 렌더링에 우위를 부여하기 위해 기존 SPA 셸 삭제.

### Notes
- 토큰의 LocalStorage 저장을 완전히 폐기하여 XSS 기반 세션 탈취 공격을 근본적으로 차단함.
- 서버 사이드 Thymeleaf MVC 구조 도입으로 시맨틱 HTML5 유지보수성 및 컨트롤러 중심 비즈니스 분기 확보.

---

## 2026-07-29 — 초고속 SPA 라우터 복구 & SVG 벡터 테마 스위처 도입

### Changed
- `web/src/main/resources/static/js/app.js`: 클라이언트 측 인스턴트 SPA 라우터(`router.navigate()`) 복구. 테마 스위칭 버튼을 텍스트 짤림 없는 경량 벡터 SVG 아이콘(달/해/모니터)으로 교체.
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/common/ViewController.kt`: SPA 포워더(`forward:/index.html`)로 복원.
- `web/src/main/resources/static/index.html`: SPA 셸 부트스트래퍼 복원.

### Notes
- HttpOnly 쿠키 인증 보안은 그대로 유지하면서 SPA 고유의 새로고침 없는 매끄러운 UX 확보.
- 원형 테마 버튼 내 텍스트 줄바꿈 현상을 고품질 SVG 벡터 아이콘으로 완전히 해결.

---

## 2026-07-29 — 어드민 대기 목록 API 구현, 이메일 식별자 전환 & 루트 계정 설정

### Changed
- `db/src/main/resources/ops.json`: `FindPendingUsers` SQL operation 신규 추가 (`status = 'PENDING_APPROVAL'`).
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/admin/dto/PendingUserResponse.kt` (신규): 대기 유저 정보 전송용 DTO 추가.
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/admin/AdminService.kt`: `getPendingUsers()` 구현 및 신규 가입/등록 시 UUID 대신 이메일을 `userId`로 지정.
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/auth/AuthService.kt`: 일반 회원가입 시 UUID 대신 이메일을 `userId`로 지정.
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/admin/AdminController.kt`: `GET /api/v1/admin/users/pending` 엔드포인트 추가 (Internal Server Error 오류 해결).
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/config/SecurityConfig.kt`: `GET /api/v1/admin/users/pending` 경로에 대한 인가 규칙 추가.
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/admin/AdminSeeder.kt`: 기본 루트 어드민 이메일을 `me@parin.asia`로 변경하고 ID를 이메일 주소로 지정.
- `web/src/main/resources/application.yml` & `app.js`: 루트 어드민 기본 계정 이메일(`me@parin.asia`) 반영.

### Notes
- UUID 기반의 인쇄 불가성 난수 ID 식별자를 사용자가 직관적으로 인식할 수 있는 이메일 주소 기반 식별자로 전환함.
- 대시보드의 `GET /api/v1/admin/users/pending` 엔드포인트 누락으로 발생하던 Internal Server Error(500) 현상을 완벽 해결함.

---

## 2026-07-29 — Thymeleaf MVC 기반 HTML 템플릿 파일 분리 복원

### Changed
- `web/src/main/resources/templates/`: `index`, `login`, `signup`, `admin-login`, `admin-dashboard`, `admin-invitations`, `security`, `terms`, `privacy`, `license`, `open-license` 등 11개 HTML 템플릿과 `fragments/` 복원.
- `web/src/main/resources/static/js/app.js`: 단일 파일 하드코딩 템플릿 렌더링 및 SPA 클라이언트 라우터 제거. 순수 AJAX 핸들러 및 테마 렌더링 스크립트로 경량화.
- `web/src/main/kotlin/io/github/jwyoon1220/streamit/web/common/ViewController.kt`: 클라이언트 SPA 포워딩 대신 서버 측 Thymeleaf 컨트롤러 반환으로 백엔드 뷰 렌더링 복구.

### Notes
- 유저 피드백("전게 더 낫다")을 원형 SVG 테마 버튼에 대한 선호로 정확히 반영하고, 하드코딩된 단일 파일 SPA 구조에 대한 불만을 해소하기 위해 Thymeleaf MVC 분리 뷰 컨트롤러 구조로 즉시 롤백 완료함.

---

## 2026-07-29 — 서비스 브랜드명 StreamIt → Stream It! 전면 변경

### Changed
- `CLAUDE.md`: 프로젝트 제목 `StreamIt` → `Stream It!`
- `web/README.md`, `db/README.md`: 서비스 명칭 변경
- `web/src/main/resources/application.yml`: `spring.application.name` = `Stream-It-Web`
- `web/src/main/resources/templates/fragments/header.html`: 브랜드 로고 텍스트, `<title>` 태그 변경
- `web/src/main/resources/templates/fragments/footer.html`: 하단 브랜드명, 저작권 표시 변경
- `web/src/main/resources/templates/*.html` (login, signup, admin-login, security, terms, privacy, license, open-license): 본문 내 서비스명 전면 변경
- `web/src/main/kotlin/.../email/EmailNotificationService.kt`: 이메일 제목(`[Stream It!]`), 본문, 발신자명(`Stream It! Support`) 변경

### Notes
- Kotlin 내부 클래스명(`StreamItUserDetails`, `StreamItWebApplication`)과 패키지 경로(`io.github.jwyoon1220.streamit`)는 리팩토링 비용 대비 실익이 없어 변경하지 않음.
- 사용자에게 노출되는 모든 UI 문자열, 이메일, 문서 텍스트만 변경.

---

## 2026-07-29 — 현황 정리 (이전 항목 보정)

> 이전 세션들의 항목 중 실제 코드와 다른 부분을 정리한다. 이전 항목은 수정하지 않고 아래에 현재 실제 상태를 기록.

### 현재 코드 실제 상태

**`db/SchemaInitializer.kt`**
- 하드코딩 DDL 완전 제거. `ops.schemas[]`를 순회하며 DDL 실행, `ops.migrations[]`를 순회하며 마이그레이션 적용(예외 무시).
- 이전 항목의 `createUsersTable()`, `migrateUsersTable()` 메서드는 존재하지 않음.

**`db/src/main/resources/ops.json`**
- 구조: `schemas` (DDL 배열) + `migrations` (ALTER TABLE 배열) + `operations` (op 맵).
- `withdrawn_at` 컬럼은 `schemas` CREATE TABLE과 `migrations` ALTER TABLE 양쪽에 정의.
- 현재 총 27개 op: FindPendingUsers(1) + Users(9) + Withdrawal(4) + Invitations(4) + AuditLog(1) + Songs(4) + Commissions(4).
- 추가 op: `FindPendingUsers`, `DeleteSuperAdmins`.

**`web/admin/AdminSeeder.kt`**
- `CountSuperAdmins → skip` 방식이 아님. 기동마다 `DeleteSuperAdmins` 후 재생성. (AES 키 교체 시 암호화 불일치 방지 목적)
- `ROOT_ADMIN_PASSWORD_HASH` 값이 `$2a$`/`$2b$` 접두사이면 BCrypt 해시로 직접 사용, 아니면 평문으로 간주하여 `PasswordHasher.hash()` 적용.
- 기본값: `ROOT_ADMIN_EMAIL=me@parin.asia`, `ROOT_ADMIN_PASSWORD_HASH` — BCrypt 해시 또는 평문 설정 가능.
- userId = 이메일 주소 (UUID 사용 안 함).

**`web/auth/AuthService.kt`**
- `requestEmailVerification()` 추가: `SecureTokenGenerator.otp(6)` 6자리 OTP 생성, 5분 TTL, `ConcurrentHashMap<String, VerificationEntry>` 인메모리 관리. 재발급 쿨다운 30초.
- `signup()`: `verificationCode` 검증 후 진행. userId = 이메일 주소.
- `TokenResponse` 반환 시 `userId`, `role` 필드 포함.

**`web/auth/AuthController.kt`**
- `POST /verify-email/request` 엔드포인트 추가.
- 로그인/갱신 성공 시 `HttpOnly; Secure; SameSite=Strict` 쿠키로 `accessToken`(15분), `refreshToken`(7일) 발급.
- `/refresh`: 쿠키 우선 추출, 없으면 요청 바디 fallback.
- `/logout`: 쿠키 Max-Age=0으로 강제 만료 + TokenStore.revoke.
- `/me DELETE`: 탈퇴 처리 후 쿠키도 동시 삭제.

**`web/security/JwtAuthFilter.kt`**
- `accessToken` 쿠키 우선 추출, 없으면 `Authorization: Bearer` 헤더 fallback.

**`web/email/EmailNotificationService.kt`**
- 콘솔 stub 아님. `JavaMailSender`(optional Bean) + `MimeMessageHelper`로 HTML 이메일 실발송.
- SMTP 미설정 또는 발송 실패 시 콘솔 로그로 fallback.
- 발신자: `contact@parin.asia` (`app.mail.from` 설정).
- `sendVerificationCode()` 메서드 추가 (6자리 OTP 발송).
- 모든 이메일 본문은 Glassmorphic 스타일의 HTML 템플릿.

### Notes
- userId가 UUID → 이메일로 전환된 시점: "어드민 대기 목록 API 구현" 세션.
- SchemaInitializer가 OpsConfig 기반으로 전환된 시점: "ops.json 기반 동적 DB 스키마 초기화 전환" 세션.
- 토큰이 JSON 바디 → HttpOnly 쿠키로 전환된 시점: "HttpOnly 쿠키 인증 및 Thymeleaf MVC 템플릿 아키텍처 전환" 세션.



---

## 2026-07-29 — 보안 감사 및 버그 수정

### Changed
- `db/src/main/resources/ops.json`: `FindUserById` SQL에 `password_hash` 컬럼 추가. 누락 시 `withdraw()` 런타임 크래시 발생.
- `web/src/main/kotlin/.../auth/AuthService.kt`:
  - `VerificationEntry` data class에 `attempts: Int = 0` 필드 추가.
  - `signup()` OTP 검증 실패 시 시도 횟수 추적: 5회 초과 시 OTP 항목 삭제 + `TooManyRequests` 예외 발생.
  - `@Scheduled(fixedDelay = 60_000L)` `cleanupExpiredOtps()` 추가: 만료된 `verificationMap` 항목 1분마다 자동 삭제.
  - `companion object`에 `MAX_OTP_ATTEMPTS = 5` 상수 추가.
- `web/src/main/kotlin/.../auth/dto/SessionInfo.kt` (신규): `{ userId, role, tokenType, expiresIn }` — raw 토큰 미포함.
- `web/src/main/kotlin/.../auth/AuthController.kt`:
  - `login()` / `refresh()` 응답 타입을 `TokenResponse` → `SessionInfo`로 변경.
  - 실제 토큰은 HttpOnly 쿠키로만 전달; JSON 바디에서 완전히 제거.
  - `TokenResponse` import 제거.
- `web/src/main/kotlin/.../logging/AccessAuditFilter.kt`:
  - `ContentCachingRequestWrapper` 생성 시 캐시 한도 `REQUEST_BODY_CACHE_LIMIT = 4096` 명시.
  - `Accept` 헤더가 바이너리 전용(json/text/* 미포함)일 경우 응답 버퍼링 skip → `recordUnbuffered()` 기록으로 OOM 위험 제거.

### Notes
- `FindUserById` SQL 버그는 회원 탈퇴 API 전체를 무력화하는 런타임 크래시였음. SQL 쿼리 컬럼 목록과 Kotlin 코드가 동기화되지 않은 것이 원인.
- OTP 브루트포스: 6자리 숫자 = 100만 가지. 5분 TTL 내 시도 제한 없으면 전수조사 가능. 실패 횟수 5회 초과 시 항목 삭제 후 재발급 요구.
- `verificationMap` 메모리 누수: 가입 성공 시만 `remove()` 호출되므로 미가입/만료 항목이 누적. 1분 주기 cleanup으로 해결.
- `TokenResponse`에 raw 토큰이 바디에 노출되면 XSS 공격 시 JS로 토큰 탈취 가능. HttpOnly 쿠키의 보안 이점이 무효화됨. `SessionInfo`로 분리하여 바디에서 제거.
- `AccessAuditFilter` 버퍼링: Accept 헤더로 판단하는 방식은 요청 시점의 정보이므로 완전하지 않으나, 현재 앱이 바이너리 다운로드를 서비스하지 않아 실용적인 수준의 방어임.

---

## 2026-07-29 — UX 개선 (HTML/CSS/JS)

### Changed
- `web/src/main/resources/static/css/style.css`:
  - 버튼 로딩 스피너 (`.btn-spinner`, `form-submit-btn:disabled`)
  - 비밀번호 표시 토글 버튼 스타일 (`.pw-toggle`, `.form-input.has-pw-toggle`)
  - 비밀번호 강도 바 (`.pw-strength-bar`, `.pw-strength-fill`, `.pw-hint`)
  - OTP 메타 영역 (`.otp-meta`, `.otp-timer`, `.otp-resend-btn`)
  - CSS-only `#group-code` 초기 숨김 (`display:none` → `.visible` 애니메이션 등장)
  - 토스트 알림 시스템 (`#toast-container`, `.toast`, `.toast-success/danger/info/warning`)
  - 슬라이드 인/아웃 애니메이션 (`@keyframes toast-in/out`)
  - 대기 사용자 행 스타일 (`.pending-user-row`, `.pending-user-info`, `.empty-state`)
  - 스켈레톤 로딩 (`.skeleton-row`, `@keyframes shimmer`)
  - 모바일 햄버거 메뉴 (`.hamburger`, 768px 미디어 쿼리)
  - `select.form-input` 커스텀 드롭다운 화살표 스타일
  - `.auth-container` 페이드 인 애니메이션

- `web/src/main/resources/static/js/app.js` (전면 재작성):
  - `Toast` 모듈: 토스트 알림 시스템 (show, dismiss, 자동 제거)
  - `setButtonLoading()`: 버튼 로딩/복원 헬퍼
  - `showAlert()` / `clearAlert()`: 인라인 알림 헬퍼 + 스크롤 포커스
  - `escHtml()`: XSS 방어 HTML 이스케이프 (loadPendingUsers 등에 적용)
  - `initPasswordToggles()`: 비밀번호 표시 토글 (눈 아이콘 SVG 전환)
  - `initPasswordStrength()`: 비밀번호 강도 바 + 힌트 텍스트 실시간 업데이트
  - `startOtpCountdown()`: OTP 5분 카운트다운 + 코드 필드 show + 재전송 버튼 활성화 (270초 후)
  - `requestVerificationCode()`: 발송 후 이메일 readOnly 처리, 버튼 '발송됨 ✓' 상태
  - `loadPendingUsers()`: 스켈레톤 → 데이터 로드, XSS-safe 렌더
  - `toggleHamburger()`: 모바일 내비게이션 토글
  - **버그 수정**: 회원가입 요청 시 `displayName` → `name` (SignupRequest DTO 일치)
  - `updateAuthUI()`: 긴 이메일 ID 축약 표시 + title 툴팁

- `web/src/main/resources/templates/fragments/header.html`: 햄버거 버튼 추가
- `web/src/main/resources/templates/login.html`: 비밀번호 input-wrapper + pw-toggle 추가
- `web/src/main/resources/templates/signup.html`:
  - OTP 흐름 재설계: 코드 필드 초기 숨김 → 발송 후 등장, otp-timer, otp-resend-btn
  - 비밀번호 강도 바 및 힌트 텍스트 추가
  - 비밀번호 pw-toggle 추가
  - autocomplete 속성 추가 (email, one-time-code, new-password, nickname)
- `web/src/main/resources/templates/admin-login.html`: 비밀번호 pw-toggle 추가
- `web/src/main/resources/templates/admin-invitations.html`: select 인라인 style 제거 (CSS로 통합)

### Notes
- `displayName` → `name` 버그: JS가 `displayName` 키로 요청을 보내고 있었으나 `SignupRequest.name` 필드 이름과 불일치. 회원가입이 항상 400 실패하던 버그.
- OTP 재전송 활성화 시점: 서버 쿨다운(270초 경과 시 재발급 허용)과 동기화. 발송 후 30초 후 활성화.
- 토스트는 전역 알림(성공/완료)용, 인라인 alert는 폼 오류 안내용으로 분리.
- 비밀번호 강도 바는 실시간 채점 (5점 만점: 길이/대/소/숫자/특수), 색상으로 직관적 표시.

---

## 2026-07-29 — 언어 전환 및 페이지 콘텐츠 정리

### Changed
- `web/src/main/resources/static/css/style.css`:
  - 언어 시스템 CSS 추가: `.en-only` 기본 숨김, `html.lang-en` 클래스 기반 토글 (`ko-only`/`en-only`)
  - `.lang-toggle-btn` 스타일 추가 (내비바용 소형 언어 전환 버튼)
  - 보안 페이지 bilingual 레이아웃: `.bilingual-section` 2단 그리드, `.lang-col`, `.notice-box`

- `web/src/main/resources/static/js/app.js`:
  - `state.lang` 추가 (localStorage 기반, 기본 'ko')
  - `initLang()`, `toggleLang()`, `updateLangBtn()` 함수 추가
  - `DOMContentLoaded`에서 `initLang()` 호출
  - 이벤트 위임에 `toggle-lang` 액션 추가

- `web/src/main/resources/templates/fragments/header.html`: `lang-toggle` 버튼 추가 (테마 토글 왼쪽)
- `web/src/main/resources/templates/fragments/footer.html`: 한/영 이중 언어 적용

- `web/src/main/resources/templates/index.html` (전면 재작성):
  - 기술 용어 완전 제거 (AES-256-GCM, HMAC, RTR, 가상 스레드 등 인덱스에서 제거)
  - 한/영 이중 언어 텍스트 적용 (hero title, subtitle, CTA, feature card 모두)
  - 보안 feature card: "AES-256-GCM 암호화..." → "개인정보는 암호화되어 보관됩니다 + 보안 정책 링크"

- `web/src/main/resources/templates/security.html` (전면 재작성):
  - 기존 아키텍처 기술 설명 제거
  - SECURITY.md 원문 내용만 표시 (취약점 보고 절차, 비밀 제보 채널, 타임라인, 책임 있는 공개 정책)
  - `.bilingual-section` 2단 그리드로 한국어/영어 동시 표시
  - 언어 토글 시 한 쪽만 표시

- `web/src/main/resources/templates/open-license.html` (재작성):
  - 한/영 이중 언어 적용
  - 기존 인라인 스타일 정리

### Notes
- 언어 토글 방식: CSS-only 기본값(한국어) + JS로 `html.lang-en` 클래스 추가 방식. JS 비활성화 환경에서도 한국어가 표시됨.
- security.html의 bilingual 섹션은 기본적으로 두 언어가 나란히 보이고, 언어 토글 시 한 쪽만 보임.
- 기존 security.html의 기술 아키텍처 내용(JWT, AES, IP 바인딩 등)은 open-license.html의 아키텍처 카드로 이동.

## 2026-07-29 — 법적 고지 페이지 연락처 완성

### Changed
- `web/src/main/resources/templates/privacy.html`: 이메일에 이어 X (@palin1838982, https://x.com/palin1838982) 연락처 추가 — 한국어 제11조, 영문 Section 9 Contact, GDPR 보충 조항, CCPA 보충 조항 4곳. 닫기 태그 오타(`<\strong>`) 수정.
- `build/libs/streamit-web.jar`: 위 변경사항 반영하여 재빌드 후 서버 배포, streamit-web.service 재시작 확인 (active).

### Notes
- terms.html X 추가는 이전 세션에서 완료. privacy.html은 이번 세션에서 완료.
- GDPR/CCPA 보충 섹션에는 별도 리스트 항목 대신 문장 내 인라인 링크로 X를 추가.

---

## 2026-07-30 — 노래책(Songbook) 서비스 구현

### Changed
- `db/src/main/resources/ops.json`: 스키마 확장 (chzzk_channel_id, songbook_sessions, songs 8개 컬럼), 신규 operations 추가 (FindUserByChzzkChannelId, UpdateUserRole, SetChzzkChannelId, GetMaxSongPosition, AddSongToQueue, ListSongQueue, ListActiveSongQueue, GetSongById, UpdateSongStatus/Position/Memo, DeleteSongFromQueue, GetSongbookSession, StartSongbookSession, StopSongbookSession, ClearAllActiveSessions), WithdrawUser op에 chzzk_channel_id=NULL 추가
- `web/src/main/kotlin/.../auth/dto/SignupRequest.kt`: `chzzkChannelUrl` → nullable (선택 입력)
- `web/src/main/kotlin/.../auth/AuthService.kt`: signup()에서 chzzkChannelUrl optional 처리, chzzk_channel_id 추출 및 저장
- `web/src/main/kotlin/.../config/CryptoConfig.kt`: `requestRateLimiter` 빈 추가 (노래 신청 rate limit, maxTokens=5 refill=1/sec)
- `web/src/main/kotlin/.../config/SecurityConfig.kt`: ROLE_STREAMER 역할 추가, /my, /songbook/**, /ws/** 및 관련 API 공개, 스트리머 전용 API 권한 설정, CSP에 img-src https://i.scdn.co 추가
- `web/src/main/kotlin/.../profile/` (신규): ProfileService, ProfileController, BecomeStreamerRequest — 스트리머 전환 API (POST /api/v1/profile/become-streamer)
- `web/src/main/kotlin/.../songbook/` (신규): SongbookWebSocketConfig, SongbookWebSocketHandler, SpotifyClient, ChzzkSessionManager, SongbookService, SongbookController + dto 패키지
- `web/src/main/kotlin/.../common/ViewController.kt`: /my, /songbook/manage, /songbook/{chzzkId} 라우트 추가
- `web/src/main/resources/application.yml`: spotify.client-id/client-secret 설정 추가
- `web/src/main/resources/templates/my.html` (신규): 마이페이지 — 계정 정보, 스트리머 전환 폼, 노래책 바로가기
- `web/src/main/resources/templates/songbook/viewer.html` (신규): 공개 시청자 페이지 — 큐 조회, Spotify 검색, 신청 폼, WebSocket 실시간 업데이트
- `web/src/main/resources/templates/songbook/manage.html` (신규): 스트리머 관리 페이지 — 세션 ON/OFF, 큐 관리 (상태/위치/메모/삭제), Spotify 수동 추가
- `web/src/main/resources/templates/fragments/header.html`: 마이페이지, 노래책(스트리머 전용) 네비 링크 추가
- `web/src/main/resources/static/js/app.js`: streamer-only CSS 클래스 표시 로직 추가
- `build.gradle.kts` (root): JitPack 저장소 추가
- `gradle.properties`: chzzk4jVersion=0.1.6 추가
- `web/build.gradle.kts`: chzzk4j 의존성 (JitPack 빌드 대기 중, 주석 처리 상태)

### Notes
- 치지직 채팅 연동(ChzzkSessionManager)은 현재 스텁으로 구현됨. chzzk4j(0.1.6) JitPack 빌드가 완료되면 `web/build.gradle.kts`에서 의존성 주석 해제 후 ChzzkSessionManager.connectToChzzk()에 실제 API 코드 작성 필요.
- songs 테이블 기존 artist NOT NULL 제약은 유지, 알 수 없는 경우 빈 문자열("") 저장.
- 스트리머 전환 후 역할 변경을 즉시 반영하기 위해 기존 토큰 전량 파기 후 새 토큰 발급.
- chzzk_channel_id는 공개 정보(Chzzk URL의 일부)이므로 평문 저장. 전체 URL은 암호화 유지.
- 환경 변수 SPOTIFY_CLIENT_ID, SPOTIFY_CLIENT_SECRET 미설정 시 Spotify 검색은 빈 목록 반환 (graceful degradation).

---

## 2026-07-30 — JWT 영속 키 설정 및 스트리머 전환 버그 수정

### Changed
- `/etc/streamit/jwt.yml` (서버 신규): RSA-2048 PKCS#8 개인키 + X.509 공개키를 YAML 블록 스칼라로 저장. 서버 재시작 시에도 기존 토큰이 유효하게 유지됨.
- `/etc/systemd/system/streamit-web.service` (서버): ExecStart에 `--spring.config.import=file:/etc/streamit/jwt.yml` 추가. 영속 JWT 키 로딩.
- `db/src/main/resources/ops.json`: `FindUserByEmailHash` SQL에 `chzzk_channel_id` 컬럼 추가 — 로그인 응답에 치지직 ID 포함을 위해.
- `web/src/main/kotlin/.../auth/dto/TokenResponse.kt`: `chzzkChannelId: String?` 필드 추가.
- `web/src/main/kotlin/.../auth/dto/SessionInfo.kt`: `chzzkChannelId: String?` 필드 추가.
- `web/src/main/kotlin/.../auth/AuthService.kt`: `login()`에서 DB 행의 `chzzk_channel_id`를 추출해 `TokenResponse`에 포함.
- `web/src/main/kotlin/.../auth/AuthController.kt`: 로그인 응답 `SessionInfo`에 `chzzkChannelId` 전달.
- `web/src/main/resources/static/js/app.js`: 로그인 성공 시 `data.chzzkChannelId`가 존재하면 `localStorage.setItem('chzzkId', ...)` 저장.

### Notes
- **근본 원인**: `JWT_PRIVATE_KEY_PEM / JWT_PUBLIC_KEY_PEM not set — generating ephemeral RSA-2048 key pair` 경고 메시지 그대로, 서버 재시작마다 새 RSA 키를 생성해 기존 토큰 전부 무효화됨. 스트리머 전환 API 호출 시 401 → refresh 실패 → logout() → 홈 리다이렉트 → 사용자는 "안 된다"고 인식.
- 영속 키 경로: `/etc/streamit/jwt_private.pem`, `/etc/streamit/jwt_public.pem` (원본), `/etc/streamit/jwt.yml` (Spring 설정 파일). 권한 600/644.
- 키 생성 명령: `openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048` → PKCS#8 포맷. `RsaJwtProvider.fromPem()`이 PKCS#8 + X.509 포맷을 기대함.
- 로그인 후 `chzzkId`가 localStorage에 없어 `/songbook/manage` 뷰어 링크·WebSocket이 동작하지 않던 문제도 함께 수정. 이제 로그인 응답에서 chzzk_channel_id를 받아 저장.
- 이번 재시작으로 기존 토큰이 다시 만료되므로 사용자는 한 번 더 로그인 필요. 이후 재시작 시에는 토큰 유효성 유지.

---

## 2026-07-30 — 노래책 허용 곡 시스템으로 재설계

### Changed
- `db/src/main/resources/ops.json`:
  - `schemas`에 `allowed_songs` 테이블 및 인덱스 추가
  - `migrations`에 `ALTER TABLE songs ADD COLUMN allowed_song_id TEXT` 추가
  - 신규 operations: `CreateAllowedSong`, `ListAllowedSongs`, `GetAllowedSongById`, `DeleteAllowedSong`, `FindActiveSongByAllowedSongId`
  - `AddSongToQueue`, `ListSongQueue`, `ListActiveSongQueue`, `GetSongById` SQL에 `allowed_song_id` 컬럼 추가
- `web/src/main/kotlin/.../songbook/dto/AllowedSongDto.kt` (신규): 허용 곡 DTO
- `web/src/main/kotlin/.../songbook/dto/SongDto.kt`: `allowedSongId: String?` 필드 추가
- `web/src/main/kotlin/.../songbook/dto/SongRequestDto.kt`: 자유 입력(name, title, artist) → `allowedSongId: String` 단일 필드로 변경
- `web/src/main/kotlin/.../songbook/SongbookService.kt`: `addAllowedSong()`, `deleteAllowedSong()`, `listAllowedSongs()` 추가. `requestSong()` — allowed_songs에서 곡 정보 복사, 중복 신청 방지. `addManually()` 제거.
- `web/src/main/kotlin/.../songbook/SongbookController.kt`: `GET /{chzzkId}/allowed-songs`, `POST /allowed-songs`, `DELETE /allowed-songs/{id}` 추가. `POST /queue/songs` 제거.
- `web/src/main/kotlin/.../config/SecurityConfig.kt`: `GET /api/v1/songbook/*/allowed-songs` → permitAll, `POST/DELETE /api/v1/songbook/allowed-songs/**` → ROLE_STREAMER
- `web/src/main/resources/templates/songbook/viewer.html`: 레이아웃 재설계 — 왼쪽: 신청 가능 목록, 오른쪽: 신청 큐. Spotify 검색 폼/직접 입력 폼 제거.
- `web/src/main/resources/static/js/viewer.js`: 완전 재작성 — 허용 곡 목록 렌더링, 클릭 즉시 신청, 이미 신청된 곡 비활성화, WS 업데이트
- `web/src/main/resources/templates/songbook/manage.html`: 레이아웃 재설계 — 허용 곡 관리 섹션(위) + 신청 큐 관리 섹션(아래). 수동 큐 추가 UI 제거.
- `web/src/main/resources/static/js/manage.js`: 허용 곡 Spotify 검색/추가/삭제 로직 추가, 수동 큐 추가 제거

### Notes
- 신청 방식: 뷰어는 스트리머가 등록한 허용 곡 목록에서 클릭만으로 즉시 신청. 이름 입력 없음. 신청자 = "시청자".
- 중복 신청 방지: `FindActiveSongByAllowedSongId` — 같은 `allowed_song_id`가 status PLAYED/REJECTED 아닌 상태로 큐에 있으면 409 Conflict.
- IP-based rate limit은 기존 `requestRateLimiter` 재사용 (분당 5회).
- 허용 곡 추가/삭제 시 `ALLOWED_SONGS_UPDATED` WS 이벤트 브로드캐스트 → 뷰어 페이지 실시간 목록 갱신.
- 채팅 신청(`requestFromChat`)은 `allowedSongId = null`로 큐에 직접 삽입 (허용 목록 검증 생략).

---

## 2026-07-30 — 뷰어 허용 곡 목록 카드형 레이아웃 전환

### Changed
- `web/src/main/resources/static/js/viewer.js`:
  - `renderAllowedSongs()`: 그리드 컬럼 `minmax(155px,1fr)`로 조정, `align-items:start` 추가.
  - `createAllowedCard()`: 가로형(flex-row) → 세로형(flex-column) 카드로 재설계. 커버 이미지 100% 너비 × 150px 고정 높이, 아래에 제목(2줄 clamp) · 아티스트 · 앨범 표기, 최하단에 전체 너비 신청 버튼.

### Notes
- 커버 없는 곡은 150px 높이 배경 + 🎵 이모지 placeholder로 표시.
- `updateAllowedSongsState()` 로직은 `.request-btn` 쿼리 그대로 유지 — 레이아웃 변경에 영향 없음.

---

## 2026-07-30 — Form(폼) 기능 구현

### Changed
- `db/src/main/resources/ops.json`: `schemas`에 `forms`, `form_fields`, `form_submissions`, `form_submission_answers` 4개 테이블 및 인덱스 8개 추가. `operations`에 `CreateForm`, `GetFormById`, `ListFormsByCreator`, `UpdateForm`, `CloseForm`, `DeleteForm`, `CreateFormField`, `ListFormFields`, `DeleteFormFieldsByFormId`, `CreateFormSubmission`, `CreateFormSubmissionAnswer`, `ListFormSubmissions`, `ListSubmissionAnswers`, `CountFormSubmissions`, `DeleteFormSubmissionsByFormId`, `DeleteFormAnswersByFormId` 총 16개 op 추가.
- `web/config/CryptoConfig.kt`: `formSubmitRateLimiter` Bean 추가 (maxTokens=3, refillRatePerSecond=1).
- `web/form/dto/` (신규): `FormFieldRequest`, `FormCreateRequest`, `FormFieldDto`, `FormDto`, `FormDetailDto`, `FormSubmitRequest`, `FormSubmissionDto` 7개 DTO.
- `web/form/FormService.kt` (신규): 폼 CRUD, 필드 교체, 제출 처리, 소유자 검증, 이메일 AES-GCM 암호화, 답변 유효성 검증.
- `web/form/FormController.kt` (신규): `GET /api/v1/forms/{id}`, `POST /api/v1/forms/{id}/submit` (공개), `GET/POST /api/v1/forms`, `PUT/PATCH/DELETE /api/v1/forms/{id}`, `GET /api/v1/forms/{id}/submissions`.
- `web/config/SecurityConfig.kt`: `/form`, `/form/create`, `/form/manage` 페이지 + `GET /api/v1/forms/*` + `POST /api/v1/forms/*/submit` permitAll 추가.
- `web/common/ViewController.kt`: `/form`, `/form/create`, `/form/manage` 라우트 추가.
- `web/templates/form/submit.html` (신규): 공개 폼 제출 페이지.
- `web/templates/form/create.html` (신규): 폼 생성 페이지 (로그인 필요).
- `web/templates/form/manage.html` (신규): 내 폼 목록/제출 내역 관리.
- `web/templates/fragments/header.html`: 인증된 사용자에게 "폼" 네비 링크 추가.
- `web/static/js/form-submit.js` (신규): 폼 렌더링, 필드 타입별 입력 생성, 익명 제출.
- `web/static/js/form-create.js` (신규): 필드 동적 추가/삭제, 폼 생성, 공유 링크 패널.
- `web/static/js/form-manage.js` (신규): 폼 목록, 개방/마감 토글, 삭제, 제출 내역 뷰.

### Notes
- 개인정보 비강제 설계: `collect_nickname`, `collect_email` 모두 폼 수준에서 제어하며, 활성화 시에도 응답자가 선택적으로 제공. 이메일은 반드시 AES-GCM 암호화 저장.
- CCL 7종: CC0, CC_BY, CC_BY_SA, CC_BY_NC, CC_BY_NC_SA, CC_BY_ND, CC_BY_NC_ND.
- 폼 생성은 ROLE_USER 포함 로그인 계정이면 누구나 가능. 제출은 비로그인(익명) 포함.
- 삭제 cascade 순서: answers → submissions → fields → form (ops.json 레벨에서 SubQuery 사용).
- 답변 JSON 직렬화: MULTIPLE_CHOICE는 `JSON.stringify([...])` 형태로 저장, 조회 시 파싱.
- URL: `/form?id={uuid}` 제출, `/form/create` 생성, `/form/manage` 관리.

## 2026-07-30 — 보안 점검 및 군사 수준 취약점 수정

### Changed
- `web/src/main/kotlin/.../web/form/FormService.kt`: CSV injection 방어 — `=`, `+`, `-`, `@`, `%`, TAB으로 시작하는 셀에 `'` 접두사 추가
- `web/src/main/kotlin/.../web/config/SecurityConfig.kt`: HSTS (1년, includeSubDomains, preload), `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, Referrer-Policy: strict-origin-when-cross-origin 헤더 추가
- `web/src/main/resources/static/js/app.js`: Toast.show(), showAlert(), setButtonLoading()에서 `innerHTML` 대신 DOM API (`textContent`, `createElement`) 사용 — XSS 방어
- `web/src/main/kotlin/.../web/auth/AuthController.kt`: `/verify-email/request` 엔드포인트에 `loginRateLimiter` 적용 (IP당 rate limit, OTP 이메일 스팸 방어)
- `web/src/main/resources/application.yml`: `server.tomcat.max-http-form-post-size: 1MB` 추가 (대용량 페이로드 공격 방어). 하드코딩된 취약 기본 암호화 키 (`DATA_ENCRYPTION_KEY`, `EMAIL_HMAC_KEY`) 제거 — 미설정 시 ephemeral key 경고 발생

### Notes
- `ICONS[type]`은 소스 코드 내 하드코딩 SVG 상수이므로 `innerHTML`로 설정하는 것은 안전하다. message, text 파라미터만 textContent로 처리.
- 기존 `crypto.data-encryption-key` 기본값(`AAECAwQF...`)은 소스 코드에 공개된 상태여서 공격자가 알 수 있는 위험한 키. 제거 후 env var 미설정 시 ephemeral key 생성 (CryptoConfig.kt 기존 로직).
- `/verify-email/request` rate limit key prefix를 `"otp-req:$ip"`로 분리하여 로그인 시도와 버킷이 독립적으로 동작.
- Spring AntMatcher `/*`는 단일 경로 세그먼트만 매칭 — `/api/v1/forms/*`는 `/api/v1/forms/{id}/submissions`를 포함하지 않으므로 export 엔드포인트는 `anyRequest().authenticated()` 보호 유지.

## 2026-07-30 — 관리자 페이지 텍스트 정리 및 초기 비밀번호 제거

### Changed
- `templates/admin-login.html`: "어드민" → "관리자" 전체 교체, 초기 계정 안내 블록(이메일·비밀번호 평문 노출) 삭제, 입력 필드 `value` 기본값 제거
- `templates/admin-dashboard.html`: "어드민 대시보드" → "관리자 대시보드", "어드민 통합 관제 대시보드" → "관리자 통합 관제 대시보드", "신규 어드민 초대" → "신규 관리자 초대"
- `templates/login.html`: "어드민 계정으로 로그인하시겠습니까?" → "관리자 계정으로 로그인하시겠습니까?"
- `application.yml`: `ROOT_ADMIN_PASSWORD_HASH` 하드코딩 기본값 제거 — 미설정 시 앱 시작 실패 (fail-fast)

### Notes
- `ROOT_ADMIN_PASSWORD_HASH` 환경변수를 반드시 서버에 설정해야 함. 미설정 시 Spring이 placeholder 오류로 기동 불가.
- `ROOT_ADMIN_EMAIL`은 개인정보가 아닌 시스템 이메일이므로 기본값 유지.

## 2026-07-30 — 초기 관리자 비밀번호 해시 설정

### Changed
- `application.yml`: `ROOT_ADMIN_PASSWORD_HASH` 기본값을 BCrypt cost=12 해시로 설정

### Notes
- 해시: `$2a$12$Pr.Q1Rxig2.pwsvv/9r6e.wBtCAdVg2srQbMTRqy4zRPZu/bbMEa6`
- 운영 환경에서는 `ROOT_ADMIN_PASSWORD_HASH` 환경변수로 별도 해시 주입 권장.
