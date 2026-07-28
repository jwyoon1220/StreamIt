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
