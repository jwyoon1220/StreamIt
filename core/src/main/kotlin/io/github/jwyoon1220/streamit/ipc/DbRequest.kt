package io.github.jwyoon1220.streamit.ipc

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Generic IPC request. The db module does not know the domain — it reads
 * allowed operations and their SQL from an external config file (ops.json).
 *
 * [op]     : operation name, must exist in ops.json
 * [params] : named parameters; order is determined by the op's param list in ops.json
 */
@Serializable
data class DbRequest(
    val op: String,
    val params: Map<String, JsonElement> = emptyMap()
)
