# Stream It! — Claude Instructions

## Project Overview

**Streaming Support Service.** 스트리머의 방송 활동을 돕는 플랫폼.

**핵심 설계 지침:**
- **성능은 우선 고려사항, 보안은 최우선 고려사항**입니다. 군사 수준의 보안을 지향하도록 설계 및 구현합니다.

계획된 기능:
- 노래책 (방송 중 신청곡 관리)
- 커미션 연결 (스트리머 ↔ 의뢰자 매칭)
- 추후 기능 확장 예정

Multi-module Gradle project (Kotlin 2.3.21, Java 21).

```
core/   — shared library (security + concurrent + ipc protocol). NO Spring.
web/    — Spring Boot 3.5.3, port 8080. HTTP/WebSocket server.
db/     — Pure Kotlin console process. Unix Domain Socket IPC proxy → SQLite.
```

## Module Rules

- `core` : No Spring annotations. Pure Kotlin/Java only.
- `db`   : No Spring. No HTTP server. Communicates only via UDS. SQL strings are hardcoded — never derived from request data.
- `web`  : Spring Boot. Business logic calls `UdsClient.send(DbRequest)` — never touches SQLite directly.

## After Every Task

**Always append a session entry to `session.md`** at the project root when a task is complete.

Format:
```
## YYYY-MM-DD — <short title>

### Changed
- <file or module>: <what changed and why>

### Notes
- <anything non-obvious, a decision made, or a constraint to remember>
```

Do not rewrite previous entries. Only append.

**If a module was modified, create or update that module's `README.md`** to reflect the current usage.

- `core/README.md` — API reference for security / concurrent / ipc packages
- `web/README.md` — how to run, configuration, how to call the db module
- `db/README.md` — env vars, ops.json format, how to run
