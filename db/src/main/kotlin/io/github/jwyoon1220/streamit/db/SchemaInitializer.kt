package io.github.jwyoon1220.streamit.db

class SchemaInitializer(private val sqlite: SqliteClient) {

    fun run() {
        createUsersTable()
        createAdminInvitationsTable()
        createAuditLogsTable()
        println("[db] Schema initialized")
    }

    private fun createUsersTable() = sqlite.execute("""
        CREATE TABLE IF NOT EXISTS users (
            id              TEXT PRIMARY KEY,
            email_hash      TEXT UNIQUE NOT NULL,
            email_enc       TEXT NOT NULL,
            email_iv        TEXT NOT NULL,
            name_enc        TEXT NOT NULL,
            name_iv         TEXT NOT NULL,
            password_hash   TEXT NOT NULL,
            role            TEXT NOT NULL DEFAULT 'ROLE_USER',
            status          TEXT NOT NULL DEFAULT 'ACTIVE',
            failed_attempts INTEGER NOT NULL DEFAULT 0,
            locked_until    TEXT,
            created_at      TEXT NOT NULL
        )
    """.trimIndent())

    private fun createAdminInvitationsTable() = sqlite.execute("""
        CREATE TABLE IF NOT EXISTS admin_invitations (
            id          TEXT PRIMARY KEY,
            email_hash  TEXT NOT NULL,
            email_enc   TEXT NOT NULL,
            email_iv    TEXT NOT NULL,
            role        TEXT NOT NULL,
            token_hash  TEXT UNIQUE NOT NULL,
            expires_at  TEXT NOT NULL,
            used        INTEGER NOT NULL DEFAULT 0,
            created_by  TEXT NOT NULL,
            created_at  TEXT NOT NULL
        )
    """.trimIndent())

    private fun createAuditLogsTable() = sqlite.execute("""
        CREATE TABLE IF NOT EXISTS audit_logs (
            id                  TEXT PRIMARY KEY,
            event_type          TEXT NOT NULL,
            user_id             TEXT,
            performing_admin_id TEXT,
            ip_address          TEXT,
            user_agent          TEXT,
            created_at          TEXT NOT NULL,
            details             TEXT
        )
    """.trimIndent())
}
