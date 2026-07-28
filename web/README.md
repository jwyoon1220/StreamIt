# web

StreamIt HTTP 서버. Spring Boot 3.5.3, 포트 8080.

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
  secret: change-this-secret-key-in-production  # 프로덕션에서 반드시 교체
  expiration: 86400000                           # 토큰 유효기간 (ms), 기본 24h

ipc:
  socket-path: /tmp/streamit-db.sock            # db 프로세스의 UDS 소켓 경로
```

`ipc.socket-path`는 `db` 모듈의 `UDS_SOCKET_PATH` 환경변수와 일치해야 한다.

---

## db 모듈 호출

비즈니스 로직에서 `UdsClient`를 주입받아 사용한다.

```kotlin
@Service
class UserService(private val udsClient: UdsClient) {

    fun findByEmail(email: String): DbResponse {
        return udsClient.send(
            DbRequest(
                op = "FindUserByEmail",
                params = mapOf("email" to JsonPrimitive(email))
            )
        )
    }

    fun createUser(username: String, email: String, passwordHash: String): DbResponse {
        return udsClient.send(
            DbRequest(
                op = "CreateUser",
                params = mapOf(
                    "id"           to JsonPrimitive(UUID.randomUUID().toString()),
                    "username"     to JsonPrimitive(username),
                    "email"        to JsonPrimitive(email),
                    "passwordHash" to JsonPrimitive(passwordHash),
                    "createdAt"    to JsonPrimitive(Instant.now().toString())
                )
            )
        )
    }
}
```

응답 처리:

```kotlin
when (val res = udsClient.send(request)) {
    is DbResponse.Rows     -> res.rows.firstOrNull()    // Map<String, JsonElement>?
    is DbResponse.Affected -> res.count                 // 영향받은 행 수
    is DbResponse.Failure  -> throw RuntimeException(res.message)
}
```

사용 가능한 operation 목록과 파라미터는 `db/src/main/resources/ops.json` 참고.

---

## IPC 설정 (IpcConfig)

`UdsClient` Bean은 `IpcConfig`가 자동으로 등록한다. 별도 설정 불필요.

```kotlin
// IpcConfig.kt — 내부 구현, 직접 수정할 일 없음
@Configuration
class IpcConfig {
    @Value("\${ipc.socket-path:/tmp/streamit-db.sock}")
    private lateinit var socketPath: String

    @Bean fun udsClient(): UdsClient = UdsClient(socketPath)
}
```

---

## 보안 유틸리티 (core 모듈에서 주입)

```kotlin
// JWT 예시
val jwt = JwtProvider(secret = jwtSecret, expirationMs = jwtExpiration)
val token = jwt.generate(subject = userId)

// 비밀번호
val hash = PasswordHasher.hash(plaintext)
val ok   = PasswordHasher.verify(plaintext, hash)

// Rate limiting
val limiter = RateLimiter(maxTokens = 20, refillRatePerSecond = 1)
if (!limiter.tryAcquire(clientIp)) { /* 429 */ }
```

자세한 API는 `core/README.md` 참고.
