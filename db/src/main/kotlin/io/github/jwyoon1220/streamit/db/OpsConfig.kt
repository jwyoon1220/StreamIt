package io.github.jwyoon1220.streamit.db

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Operation definition loaded from ops.json.
 *
 * [sql]    : parameterized SQL with ? placeholders
 * [params] : ordered list of param names; maps to ? slots in order
 * [mode]   : QUERY (returns rows) or EXECUTE (returns affected row count)
 */
@Serializable
data class OpSpec(
    val sql: String,
    val params: List<String> = emptyList(),
    val mode: Mode = Mode.QUERY
) {
    @Serializable
    enum class Mode { QUERY, EXECUTE }
}

@Serializable
data class OpsConfig(
    val schemas: List<String> = emptyList(),
    val migrations: List<String> = emptyList(),
    val operations: Map<String, OpSpec>
) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /**
         * Loads from [path] if given (external file), otherwise falls back to
         * the bundled /ops.json in the classpath.
         *
         * Set env var OPS_CONFIG_PATH to override the bundled default.
         */
        fun load(path: String?): OpsConfig {
            val text = if (path != null) {
                File(path).readText()
            } else {
                OpsConfig::class.java.getResourceAsStream("/ops.json")
                    ?.bufferedReader()?.readText()
                    ?: throw IllegalStateException(
                        "No /ops.json found in classpath. Set OPS_CONFIG_PATH to an external file."
                    )
            }
            return json.decodeFromString(text)
        }
    }
}
