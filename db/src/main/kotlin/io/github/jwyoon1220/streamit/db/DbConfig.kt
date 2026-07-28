package io.github.jwyoon1220.streamit.db

data class DbConfig(
    val dbPath: String,
    val socketPath: String,
    val opsConfigPath: String?   // null = use bundled /ops.json from classpath
) {
    companion object {
        fun load(): DbConfig {
            fun require(name: String): String =
                System.getenv(name) ?: throw IllegalStateException("Missing required env var: $name")

            return DbConfig(
                dbPath = require("SQLITE_DB_PATH"),
                socketPath = require("UDS_SOCKET_PATH"),
                opsConfigPath = System.getenv("OPS_CONFIG_PATH")  // optional
            )
        }
    }
}
