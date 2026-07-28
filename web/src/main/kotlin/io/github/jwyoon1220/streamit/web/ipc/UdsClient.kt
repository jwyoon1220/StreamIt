package io.github.jwyoon1220.streamit.web.ipc

import io.github.jwyoon1220.streamit.ipc.DbRequest
import io.github.jwyoon1220.streamit.ipc.DbResponse
import io.github.jwyoon1220.streamit.ipc.IpcException
import io.github.jwyoon1220.streamit.ipc.IpcProtocol
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.SocketChannel

/**
 * Sends a typed [DbRequest] to the db process over a Unix Domain Socket
 * and returns the typed [DbResponse].
 *
 * Opens a new connection per request — UDS connect is ~microseconds and this
 * pairs naturally with Java 21 virtual threads (each request parks its VT on I/O,
 * not a carrier thread).
 *
 * No Spring annotations — instantiated via [IpcConfig] @Bean.
 */
class UdsClient(socketPath: String) {

    private val address = UnixDomainSocketAddress.of(socketPath)

    fun send(request: DbRequest): DbResponse {
        SocketChannel.open(StandardProtocolFamily.UNIX).use { channel ->
            channel.connect(address)
            IpcProtocol.writeRequest(channel, request)
            return IpcProtocol.readResponse(channel)
                ?: throw IpcException("db process closed the connection before sending a response")
        }
    }
}
