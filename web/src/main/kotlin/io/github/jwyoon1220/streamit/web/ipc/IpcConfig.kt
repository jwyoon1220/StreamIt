package io.github.jwyoon1220.streamit.web.ipc

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class IpcConfig {

    @Value("\${ipc.socket-path:/tmp/streamit-db.sock}")
    private lateinit var socketPath: String

    @Bean
    fun udsClient(): UdsClient = UdsClient(socketPath)
}
