package io.github.jwyoon1220.streamit.ipc

import kotlinx.serialization.json.Json
import java.io.EOFException
import java.nio.ByteBuffer
import java.nio.channels.ReadableByteChannel
import java.nio.channels.WritableByteChannel

/**
 * Length-prefixed JSON framing over any byte channel (UDS, pipe, etc.).
 *
 * Wire format:
 *   [4 bytes: big-endian signed int — payload length in bytes]
 *   [N bytes: UTF-8 JSON payload]
 *
 * Reads return null on clean EOF (connection closed by remote).
 * Throws [IpcException] on malformed frames or truncated streams.
 */
object IpcProtocol {

    private const val MAX_FRAME_SIZE = 1 * 1024 * 1024  // 1 MB — prevents OOM on bad length fields

    private val json = Json { classDiscriminator = "type" }

    // ── Write ─────────────────────────────────────────────────────────────────

    fun writeRequest(channel: WritableByteChannel, request: DbRequest) {
        write(channel, json.encodeToString(request).toByteArray(Charsets.UTF_8))
    }

    fun writeResponse(channel: WritableByteChannel, response: DbResponse) {
        write(channel, json.encodeToString(response).toByteArray(Charsets.UTF_8))
    }

    private fun write(channel: WritableByteChannel, bytes: ByteArray) {
        val frame = ByteBuffer.allocate(4 + bytes.size)
        frame.putInt(bytes.size)
        frame.put(bytes)
        frame.flip()
        // Loop required: WritableByteChannel.write() may not drain the buffer in one call
        while (frame.hasRemaining()) channel.write(frame)
    }

    // ── Read ──────────────────────────────────────────────────────────────────

    /** Returns null on clean EOF (remote closed the connection). */
    fun readRequest(channel: ReadableByteChannel): DbRequest? {
        val bytes = readFrame(channel) ?: return null
        return runCatching { json.decodeFromString<DbRequest>(String(bytes, Charsets.UTF_8)) }
            .getOrElse { throw IpcException("Failed to decode DbRequest: ${it.message}") }
    }

    /** Returns null on clean EOF. */
    fun readResponse(channel: ReadableByteChannel): DbResponse? {
        val bytes = readFrame(channel) ?: return null
        return runCatching { json.decodeFromString<DbResponse>(String(bytes, Charsets.UTF_8)) }
            .getOrElse { throw IpcException("Failed to decode DbResponse: ${it.message}") }
    }

    private fun readFrame(channel: ReadableByteChannel): ByteArray? {
        val lenBuf = ByteBuffer.allocate(4)
        if (!readFully(channel, lenBuf)) return null  // clean EOF before any bytes

        val length = lenBuf.flip().int
        if (length <= 0 || length > MAX_FRAME_SIZE)
            throw IpcException("Invalid frame length: $length")

        val bodyBuf = ByteBuffer.allocate(length)
        if (!readFully(channel, bodyBuf))
            throw IpcException("Unexpected EOF reading frame body (expected $length bytes)")

        return bodyBuf.flip().array()
    }

    /**
     * Reads until [buf] is full.
     * Returns false if EOF is reached before any bytes are read (clean close).
     * Throws [EOFException] if EOF occurs mid-read.
     */
    private fun readFully(channel: ReadableByteChannel, buf: ByteBuffer): Boolean {
        var totalRead = 0
        while (buf.hasRemaining()) {
            val n = channel.read(buf)
            when {
                n == -1 && totalRead == 0 -> return false  // clean EOF
                n == -1 -> throw EOFException("Channel closed after $totalRead bytes")
                else -> totalRead += n
            }
        }
        return true
    }
}

class IpcException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
