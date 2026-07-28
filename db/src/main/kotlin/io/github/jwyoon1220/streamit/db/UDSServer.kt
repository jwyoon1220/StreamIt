package io.github.jwyoon1220.streamit.db

import io.github.jwyoon1220.streamit.concurrent.VirtualThreadPool
import java.net.StandardProtocolFamily
import java.nio.channels.ClosedChannelException
import java.nio.channels.ServerSocketChannel
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions

class UDSServer(
    private val config: DbConfig,
    private val dispatcher: RequestDispatcher
) {

    @Volatile private var stopped = false
    private lateinit var serverChannel: ServerSocketChannel

    fun start() {
        val path = Path.of(config.socketPath)

        // Remove stale socket from a previous unclean shutdown
        if (Files.exists(path)) {
            Files.delete(path)
            println("[UdsServer] Removed stale socket: $path")
        }

        serverChannel = ServerSocketChannel.open(StandardProtocolFamily.UNIX)
        serverChannel.bind(java.net.UnixDomainSocketAddress.of(path))

        // Restrict socket to the owning user only (Linux/macOS)
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            Files.setPosixFilePermissions(path, PosixFilePermissions.fromString("rw-------"))
        }

        println("[UdsServer] Listening on $path")

        while (!stopped) {
            try {
                val client = serverChannel.accept()
                VirtualThreadPool.io.submit {
                    ConnectionHandler(client, dispatcher).handle()
                }
            } catch (e: ClosedChannelException) {
                // stop() closed the server channel — exit the accept loop
                break
            } catch (e: Exception) {
                if (!stopped) System.err.println("[UdsServer] Accept error: ${e.message}")
            }
        }

        println("[UdsServer] Stopped.")
    }

    fun stop() {
        stopped = true
        runCatching { serverChannel.close() }
    }
}
