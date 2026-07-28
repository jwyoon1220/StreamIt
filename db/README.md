# db

StreamIt DB 프록시 프로세스. Spring 없는 순수 Kotlin 콘솔 프로그램.

Unix Domain Socket으로 `web` 프로세스의 요청을 받아 SQLite에 쿼리를 실행한다.
도메인 로직이 없다 — 어떤 SQL을 실행할지는 전적으로 `ops.json` 설정 파일이 결정한다.

---

## 실행

### 환경 변수

| 변수 | 필수 | 설명 |
|------|------|------|
| `SQLITE_DB_PATH` | 필수 | SQLite 파일 경로 (없으면 자동 생성) |
| `UDS_SOCKET_PATH` | 필수 | UDS 소켓 파일 경로 |
| `OPS_CONFIG_PATH` | 선택 | 외부 ops.json 경로. 미지정 시 classpath `/ops.json` 사용 |

```bash
export SQLITE_DB_PATH=./streamit.db
export UDS_SOCKET_PATH=/tmp/streamit-db.sock

./gradlew :db:run
```

빌드된 JAR로 실행:

```bash
./gradlew :db:installDist
SQLITE_DB_PATH=./streamit.db UDS_SOCKET_PATH=/tmp/streamit-db.sock \
  ./db/build/install/db/bin/db
```

---

## ops.json

`db`가 허용하는 operation의 화이트리스트. 이 목록에 없는 op는 즉시 거부된다.

### 형식

```json
{
  "operations": {
    "OperationName": {
      "sql": "SELECT ... WHERE col = ?",
      "params": ["paramName"],
      "mode": "QUERY"
    },
    "AnotherOp": {
      "sql": "INSERT INTO ... VALUES (?, ?)",
      "params": ["fieldA", "fieldB"],
      "mode": "EXECUTE"
    }
  }
}
```

| 필드 | 타입 | 설명 |
|------|------|------|
| `sql` | string | `?` 플레이스홀더를 사용하는 parameterized SQL |
| `params` | string[] | 파라미터 이름 순서. `DbRequest.params` 맵에서 이 순서로 `?`에 바인딩됨 |
| `mode` | `QUERY` \| `EXECUTE` | `QUERY` → `DbResponse.Rows`, `EXECUTE` → `DbResponse.Affected` |

`params`를 생략하면 빈 배열로 처리된다 (파라미터 없는 쿼리).

### 기본 번들 (classpath `/ops.json`)

| Operation | Mode | 설명 |
|-----------|------|------|
| `FindUserByEmail` | QUERY | email → `id, password_hash` |
| `FindUserById` | QUERY | id → `id, username, email, created_at` |
| `CreateUser` | EXECUTE | 유저 생성 |
| `UpdatePassword` | EXECUTE | 비밀번호 변경 |
| `AddSong` | EXECUTE | 신청곡 추가 |
| `ListSongs` | QUERY | 스트리머별 미재생 신청곡 목록 |
| `MarkSongPlayed` | EXECUTE | 재생 완료 처리 |
| `RemoveSong` | EXECUTE | 신청곡 삭제 |
| `CreateCommission` | EXECUTE | 커미션 생성 |
| `FindCommissionById` | QUERY | 커미션 단건 조회 |
| `ListCommissions` | QUERY | 스트리머별 커미션 목록 |
| `UpdateCommissionStatus` | EXECUTE | 커미션 상태 변경 |

### 새 operation 추가

ops.json에 항목만 추가하면 된다. 코드 변경 없음. 외부 파일을 사용할 경우 프로세스를 재시작해야 반영된다.

---

## 보안 특성

- **SQL injection 구조적 불가**: 모든 SQL은 ops.json에 하드코딩. `web`은 SQL 문자열을 전달할 수 없고 파라미터 값만 전달할 수 있다.
- **화이트리스트**: ops.json에 없는 operation은 `DbResponse.Failure`로 즉시 거부.
- **TCP 포트 없음**: UDS만 사용. 네트워크 스캔으로 발견 불가.
- **소켓 권한**: 시작 시 `rw-------` 설정. 동일 OS 유저만 접근 가능.
- **스택 트레이스 미전달**: 예외 `message`만 `web`으로 전송. 내부 구조 노출 없음.

---

## 아키텍처

```
[web process]
  UdsClient.send(DbRequest)
       │
       │  Unix Domain Socket  /tmp/streamit-db.sock
       ▼
[db process]
  UDSServer (accept loop, virtual threads)
    └─ ConnectionHandler (per connection)
         └─ RequestDispatcher
              └─ OpsConfig  ←  ops.json
              └─ SqliteClient (single connection + ReentrantLock, WAL mode)
                   └─  streamit.db  (SQLite file)
```

- 연결당 Virtual Thread 하나.
- SQLite 단일 `Connection` + `ReentrantLock` 직렬화 (WAL 모드로 읽기 동시성 확보).
