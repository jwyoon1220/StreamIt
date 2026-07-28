# core

StreamIt 공유 라이브러리. Spring 없는 순수 Kotlin/Java.

`web`과 `db` 모듈이 이 모듈에 의존한다. 세 패키지로 구성된다.

---

## security

### AesGcmCipher

AES-256-GCM 대칭 암호화. 이메일/이름 등 민감 필드를 DB에 저장할 때 사용.

```kotlin
// 32바이트 키 (base64 인코딩된 환경변수에서 로드)
val cipher = AesGcmCipher.fromBase64(base64Key)

val encrypted = cipher.encrypt("user@example.com")
// encrypted.ciphertext — base64 암호문
// encrypted.iv         — base64 12바이트 IV (호출마다 새로 생성)

val plaintext = cipher.decrypt(encrypted)
```

- 호출마다 새 IV(`SecureRandom` 12바이트) 생성 → 동일 평문이어도 암호문 다름.
- GCM 태그 128비트. 무결성 검증 포함.
- Spring Bean: `CryptoConfig.aesGcmCipher()` — `DATA_ENCRYPTION_KEY` 환경변수 로드.

---

### RsaJwtProvider

RS256 JWT Access Token 발급 및 검증.

```kotlin
// 프로덕션: PEM 파일에서 로드
val (privateKey, publicKey) = RsaJwtProvider.fromPem(privatePem, publicPem)
val provider = RsaJwtProvider(privateKey, publicKey, accessExpirationMs = 900_000L)

// 개발: ephemeral RSA-2048 생성
val kp = RsaJwtProvider.generateKeyPair()
val devProvider = RsaJwtProvider(kp.private as RSAPrivateKey, kp.public as RSAPublicKey, 900_000L)

// 토큰 발급
val token = provider.generateAccessToken(
    subject = userId,
    claims  = mapOf("role" to "ROLE_ADMIN", "ip" to clientIp)
)

// 토큰 검증
val claims = provider.validateAccessToken(token)  // null if invalid/expired
val subject = provider.subject(token)             // null if invalid
```

- JJWT 0.12.x, `Jwts.SIG.RS256` 명시.
- Spring Bean: `RsaJwtConfig.rsaJwtProvider()` — PEM 미설정 시 ephemeral 키로 기동 (재시작 시 모든 토큰 무효).
- `fromPem`: PKCS#8 private + X.509 public PEM. BouncyCastle 없이 순수 Java.

---

### TokenStore (Redis-like 인메모리 Refresh Token 스토어)

Refresh Token Rotation(RTR) 패턴을 위한 인메모리 토큰 저장소.

```kotlin
val store = TokenStore(cleanupIntervalSeconds = 60)

// 토큰 저장 (tokenHash = SHA-256(rawToken))
store.put(tokenHash, userId, familyId = UUID.randomUUID().toString(),
          ttlMs = 604_800_000L, ipAddress = "1.2.3.4", userAgent = "...")

// 토큰 조회 — 만료 시 null, revoked 포함 Entry 반환 (재사용 탐지용)
val entry = store.find(tokenHash)
if (entry != null && entry.revoked) {
    store.revokeFamily(entry.familyId)  // RTR: 같은 family 전체 폐기
}

// 단일 폐기 (RTR rotate 시 구 토큰)
store.revoke(tokenHash)

// family 전체 폐기 (토큰 재사용 탐지 시)
store.revokeFamily(familyId)
```

- `ConcurrentHashMap` 기반. 60초마다 만료 Entry 자동 제거.
- `revoked=true` Entry는 만료 전까지 보존 → 동일 토큰 재사용 시 탐지 가능.
- Spring Bean: `CryptoConfig.tokenStore()`.
- 서버 재시작 시 전체 초기화 → 재로그인 필요.

---

### JwtProvider (레거시 — deprecated)

```kotlin
val jwt = JwtProvider(secret = "...", expirationMs = 86_400_000L)

val token = jwt.generate(subject = userId, claims = mapOf("role" to "streamer"))
val claims = jwt.validate(token)   // null if invalid or expired
val sub    = jwt.subject(token)    // null if invalid
val expired = jwt.isExpired(token)
```

- HS256. 신규 코드에는 사용하지 않는다 — `RsaJwtProvider`(RS256)로 대체됨.

---

### PasswordHasher

```kotlin
val hash = PasswordHasher.hash("plaintext")
val ok   = PasswordHasher.verify("plaintext", hash)
```

- BCrypt cost=12. object 싱글톤, 인스턴스 생성 불필요.

---

### RateLimiter

```kotlin
val limiter = RateLimiter(maxTokens = 10, refillRatePerSecond = 1)

if (!limiter.tryAcquire(ip)) {
    // 429 Too Many Requests
}
val remaining = limiter.remaining(ip)
limiter.reset(ip)
```

- Lock-free 토큰 버킷. key별 독립 버킷.
- 10분간 idle 상태인 버킷은 자동 제거.

---

### HmacSigner

```kotlin
val signer = HmacSigner(secret = "webhook-secret")

val sig = signer.sign(payload)
val ok  = signer.verify(payload, sig)   // constant-time XOR (타이밍 공격 방어)
```

- 매 호출마다 새 Mac 인스턴스 생성 → virtual thread 환경에서 ThreadLocal 핀닝 없음.

---

### SecureTokenGenerator

```kotlin
val token = SecureTokenGenerator.token()      // URL-safe base64, 32바이트 기본
val hex   = SecureTokenGenerator.hex()        // hex 문자열, 32바이트 기본
val otp   = SecureTokenGenerator.otp(6)       // 6자리 숫자 문자열
```

- object 싱글톤. `SecureRandom` 사용.

---

### IpBlocklist

```kotlin
val blocklist = IpBlocklist(
    defaultBlockDurationMs = 3_600_000L,  // 1시간
    autoBanThreshold = 10                 // 10회 위반 시 자동 차단
)

if (blocklist.isBlocked(ip)) return  // O(1)

val autoBanned = blocklist.recordViolation(ip)
blocklist.block(ip, durationMs = 60_000L)
blocklist.unblock(ip)
val count = blocklist.violationCount(ip)
```

---

## concurrent

### VirtualThreadPool

```kotlin
VirtualThreadPool.io.submit {
    // I/O 작업 (HTTP, DB, 파일, WebSocket)
}

VirtualThreadPool.cpu.submit {
    // CPU 집약 작업 (해싱, 인코딩, 압축)
}

// 종료 시
VirtualThreadPool.shutdown()
```

- `io`: Virtual Thread (무제한). I/O 대기 중 캐리어 스레드를 점유하지 않는다.
- `cpu`: Platform Thread (코어 수). `synchronized` 블록이 있는 라이브러리는 여기서 실행.

---

### LockFreeQueues

```kotlin
val spsc   = LockFreeQueues.spsc<T>(capacity = 1024)       // 생산자 1 / 소비자 1
val mpsc   = LockFreeQueues.mpsc<T>(capacity = 1024)       // 생산자 N / 소비자 1
val mpscUb = LockFreeQueues.mpscUnbounded<T>()             // 무제한 MPSC
val mpmc   = LockFreeQueues.mpmc<T>(capacity = 1024)       // 생산자 N / 소비자 N

queue.offer(item)
val item = queue.poll()   // null if empty
```

- JCTools 기반. 락 없이 CAS만 사용.

---

### ObjectPool

```kotlin
val pool = ObjectPool(
    capacity = 64,
    factory  = { StringBuilder() },
    reset    = { it.clear() }
)

pool.use { sb ->
    sb.append("hello")
    // 블록 종료 시 자동 반납
}

val obj = pool.borrow()
pool.release(obj)

pool.close()
```

---

### CircuitBreaker

```kotlin
val cb = CircuitBreaker(
    failureThreshold = 5,       // 연속 실패 5회 → OPEN
    successThreshold = 2,       // HALF_OPEN에서 연속 성공 2회 → CLOSED
    openDurationMs   = 30_000L  // 30초 후 HALF_OPEN 전이
)

val result = cb.execute {
    // 보호할 코드 (예외 발생 시 실패로 기록)
}

cb.currentState  // CLOSED / OPEN / HALF_OPEN
cb.reset()
```

- OPEN 상태에서 호출 시 `CircuitOpenException` 즉시 throw.
- 모든 상태 전이는 CAS. 락 없음.

---

### StripedLock

```kotlin
val locks = StripedLock(stripes = 64)

locks.withLock(userId) {
    // userId로 해시된 stripe 락 획득
}

val acquired = locks.tryLock(userId)
if (acquired) {
    try { /* ... */ } finally { locks.unlock(userId) }
}
```

- `ReentrantLock` 사용 → virtual thread 핀닝 없음.
- Wang/Jenkins 해시로 편향 분산.

---

## ipc

`web` ↔ `db` 프로세스 간 통신 프로토콜. 양쪽 모두 이 타입을 공유한다.

### DbRequest

```kotlin
DbRequest(
    op = "FindUserByEmail",
    params = mapOf("email" to JsonPrimitive("a@b.com"))
)
```

- `op`: ops.json에 정의된 operation 이름.
- `params`: 이름 기반 파라미터 맵. 순서는 ops.json의 `params` 배열이 결정한다.

### DbResponse

```kotlin
when (val res = udsClient.send(request)) {
    is DbResponse.Rows     -> res.rows       // List<Map<String, JsonElement>>
    is DbResponse.Affected -> res.count      // Int (영향받은 행 수)
    is DbResponse.Failure  -> res.message    // String (스택 트레이스 없음)
}
```

### IpcProtocol

직접 사용할 일은 없다. `UdsClient`(web)와 `ConnectionHandler`(db)가 내부적으로 호출.

와이어 포맷: `[4바이트 big-endian 길이][N바이트 UTF-8 JSON]`, 최대 1MB.
