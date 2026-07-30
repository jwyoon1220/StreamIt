package io.github.jwyoon1220.streamit.web.common

import jakarta.servlet.http.HttpServletRequest
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import java.security.MessageDigest

fun Map<String, JsonElement>.getString(key: String): String =
    (this[key] as? JsonPrimitive)?.content
        ?: error("Missing or null field '$key' in IPC row")

fun Map<String, JsonElement>.getStringOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull

fun Map<String, JsonElement>.getInt(key: String): Int =
    (this[key] as? JsonPrimitive)?.longOrNull?.toInt()
        ?: error("Missing or null integer field '$key' in IPC row")

fun jsonParams(vararg pairs: Pair<String, Any?>): Map<String, JsonElement> =
    pairs.associate { (key, value) ->
        key to when (value) {
            null -> JsonNull
            is String -> JsonPrimitive(value)
            is Long -> JsonPrimitive(value)
            is Int -> JsonPrimitive(value.toLong())
            is Boolean -> JsonPrimitive(value)
            else -> JsonPrimitive(value.toString())
        }
    }

fun sha256Hex(input: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return bytes.joinToString("") { "%02x".format(it) }
}

fun extractClientIp(request: HttpServletRequest): String =
    request.getHeader("CF-Connecting-IP")
        ?: request.getHeader("X-Real-IP")
        ?: request.getHeader("X-Forwarded-For")?.split(",")?.firstOrNull()?.trim()
        ?: request.remoteAddr
