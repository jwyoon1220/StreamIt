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
