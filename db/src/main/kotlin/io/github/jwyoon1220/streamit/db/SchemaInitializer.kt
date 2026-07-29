package io.github.jwyoon1220.streamit.db

class SchemaInitializer(
    private val sqlite: SqliteClient,
    private val ops: OpsConfig
) {

    fun run() {
        // 1. Run dynamic schemas (DDLs)
        ops.schemas.forEach { ddl ->
            sqlite.execute(ddl)
        }

        // 2. Run dynamic migrations (swallow exceptions for idempotency)
        ops.migrations.forEach { migration ->
            try {
                sqlite.execute(migration)
            } catch (e: Exception) {
                // Ignore error (e.g., column already exists)
            }
        }
        println("[db] Schema initialized")
    }
}
