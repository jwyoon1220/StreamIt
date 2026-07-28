package io.github.jwyoon1220.streamit.db

import io.github.jwyoon1220.streamit.ipc.DbRequest
import io.github.jwyoon1220.streamit.ipc.DbResponse
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Config-driven dispatcher. No domain knowledge lives here — SQL and param
 * ordering are defined entirely in ops.json (or the file at OPS_CONFIG_PATH).
 *
 * Security: [req.op] must exist as a key in [ops]. Unknown operations are
 * rejected immediately. Request params are always passed as PreparedStatement
 * parameters — never interpolated into SQL.
 */
class RequestDispatcher(private val sqlite: SqliteClient, private val ops: OpsConfig) {

    fun dispatch(req: DbRequest): DbResponse = try {
        val spec = ops.operations[req.op]
            ?: return DbResponse.Failure("Unknown operation: '${req.op}'")

        val params: List<Any?> = spec.params.map { name ->
            req.params[name]?.toJdbcValue()
        }

        when (spec.mode) {
            OpSpec.Mode.QUERY -> {
                val rows = sqlite.query(spec.sql, params)
                DbResponse.Rows(rows.map { row -> row.mapValues { (_, v) -> v.toJsonElement() } })
            }
            OpSpec.Mode.EXECUTE -> {
                DbResponse.Affected(sqlite.execute(spec.sql, params))
            }
        }
    } catch (e: Exception) {
        System.err.println("[Dispatcher] '${req.op}' failed: ${e.message}")
        DbResponse.Failure(e.message ?: "internal error")
    }
}

// ── JsonElement → JDBC ───────────────────────────────────────────────────────

private fun JsonElement.toJdbcValue(): Any? = when (this) {
    is JsonNull -> null
    is JsonPrimitive -> when {
        isString -> contentOrNull
        booleanOrNull != null -> if (booleanOrNull!!) 1L else 0L   // SQLite stores bools as INTEGER
        longOrNull != null -> longOrNull
        doubleOrNull != null -> doubleOrNull
        else -> contentOrNull
    }
    else -> toString()
}

// ── JDBC → JsonElement ───────────────────────────────────────────────────────

private fun Any?.toJsonElement(): JsonElement = when (this) {
    null -> JsonNull
    is String -> JsonPrimitive(this)
    is Long -> JsonPrimitive(this)
    is Int -> JsonPrimitive(this.toLong())
    is Double -> JsonPrimitive(this)
    is Float -> JsonPrimitive(this.toDouble())
    is Boolean -> JsonPrimitive(this)
    is ByteArray -> JsonPrimitive(this.toString(Charsets.UTF_8))
    else -> JsonPrimitive(this.toString())
}
