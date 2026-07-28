package io.github.jwyoon1220.streamit.db

import io.github.jwyoon1220.streamit.ipc.DbResponse
import io.github.jwyoon1220.streamit.ipc.IpcException
import io.github.jwyoon1220.streamit.ipc.IpcProtocol
import java.nio.channels.SocketChannel

/**
 * Handles a single client connection inside a virtual thread.
 *
 * Supports persistent connections: reads multiple sequential requests until EOF.
 * The web side sends one request and closes the channel (per-request connections),
 * so typically this loop runs exactly once per connection.
 */
class ConnectionHandler(
    private val channel: SocketChannel,
    private val dispatcher: RequestDispatcher
) {

    fun handle() {
        try {
            while (true) {
                val req = IpcProtocol.readRequest(channel) ?: break  // clean EOF
                val res = try {
                    dispatcher.dispatch(req)
                } catch (e: Exception) {
                    DbResponse.Failure(e.message ?: "dispatch error")
                }
                IpcProtocol.writeResponse(channel, res)
            }
        } catch (e: IpcException) {
            System.err.println("[ConnectionHandler] Protocol error: ${e.message}")
        } catch (e: Exception) {
            System.err.println("[ConnectionHandler] I/O error: ${e.message}")
        } finally {
            runCatching { channel.close() }
        }
    }
}
