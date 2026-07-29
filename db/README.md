# db

Stream It! DB 프록시 프로세스. Spring 없는 순수 Kotlin 콘솔 프로그램.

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

## 스키마 자동 생성

기동 시 `SchemaInitializer`가 `ops.json`의 `schemas` 필드에 정의된 DDL 리스트와 `migrations` 리스트를 동적으로 읽어 실행한다.

| 테이블 | 용도 |
|--------|------|
| `users` | 이메일/이름 AES-256-GCM 암호화, HMAC 이메일 인덱스, BCrypt 비밀번호 |
| `admin_invitations` | 관리자 초대 (SHA-256 토큰 해시, 만료 시각) |
| `audit_logs` | 이벤트 감사 로그 (USER_SIGNUP, LOGIN_SUCCESS 등) |
| `songs` | 신청곡 (스트리머별 신청곡 목록 및 재생 완료 관리) |
| `commissions` | 커미션 (스트리머 ↔ 의뢰인 커미션 생성 및 상태 관리) |

---

## ops.json

`db`가 생성할 스키마, 기동 시 적용할 마이그레이션 DDL, 그리고 허용하는 operation의 화이트리스트. 이 목록에 없는 op는 즉시 거부된다.

### 형식

```json
{
  "schemas": [
    "CREATE TABLE IF NOT EXISTS table_name (...)",
    "CREATE INDEX IF NOT EXISTS index_name ON table_name (...)"
  ],
  "migrations": [
    "ALTER TABLE table_name ADD COLUMN column_name TYPE"
  ],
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
| `schemas` | string[] | 기동 시 순차 실행될 테이블 및 인덱스 생성 DDL 리스트 |
| `migrations` | string[] | 기동 시 순차 실행될 마이그레이션 DDL 리스트 (멱등성을 위해 에러 무시) |
| `operations` | object | 실행 가능한 데이터베이스 Operation 화이트리스트 |
| `sql` | string | `?` 플레이스홀더를 사용하는 parameterized SQL |
| `params` | string[] | 파라미터 이름 순서. `DbRequest.params` 맵에서 이 순서로 `?`에 바인딩됨 |
| `mode` | `QUERY` \| `EXECUTE` | `QUERY` → `DbResponse.Rows`, `EXECUTE` → `DbResponse.Affected` |

`params`를 생략하면 빈 배열로 처리된다 (파라미터 없는 쿼리).

### 기본 번들 (classpath `/ops.json`)

**Users**

| Operation | Mode | 설명 |
|-----------|------|------|
| `FindUserByEmailHash` | QUERY | HMAC 이메일 해시로 유저 조회 |
| `FindUserById` | QUERY | id로 유저 전체 컬럼 조회 |
| `CreateUser` | EXECUTE | 유저 생성 (암호화 이메일/이름/치지직 URL, BCrypt 비밀번호). 관리자는 chzzk 필드 null 가능 |
| `UpdateUserStatus` | EXECUTE | 유저 상태(ACTIVE/LOCKED/PENDING_APPROVAL) 변경 |
| `IncrementFailedAttempts` | EXECUTE | 로그인 실패 횟수 +1 |
| `ResetUser` | EXECUTE | 실패 횟수 0 + locked_until NULL + status=ACTIVE 초기화 |
| `LockUser` | EXECUTE | status=LOCKED + locked_until 설정 |
| `CountSuperAdmins` | QUERY | ROLE_SUPER_ADMIN 유저 수 (루트 어드민 시딩 판단용) |

**Admin Invitations**

| Operation | Mode | 설명 |
|-----------|------|------|
| `CreateInvitation` | EXECUTE | 관리자 초대 레코드 생성 (24시간 유효) |
| `FindInvitationByTokenHash` | QUERY | 토큰 해시로 초대 조회 (used 여부 포함) |
| `FindActiveInvitationByEmailHash` | QUERY | 미사용 + 미만료 초대 조회 |
| `MarkInvitationUsed` | EXECUTE | 초대 used=1 처리 |

**Audit Logs**

| Operation | Mode | 설명 |
|-----------|------|------|
| `CreateAuditLog` | EXECUTE | 감사 로그 기록 |

**Songs**

| Operation | Mode | 설명 |
|-----------|------|------|
| `AddSong` | EXECUTE | 신청곡 추가 |
| `ListSongs` | QUERY | 스트리머별 미재생 신청곡 목록 |
| `MarkSongPlayed` | EXECUTE | 재생 완료 처리 |
| `RemoveSong` | EXECUTE | 신청곡 삭제 |

**Commissions**

| Operation | Mode | 설명 |
|-----------|------|------|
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
