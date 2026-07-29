package io.github.jwyoon1220.streamit.db

import io.github.jwyoon1220.streamit.concurrent.VirtualThreadPool

fun main() {
    val config = DbConfig.load()
    val ops = OpsConfig.load(config.opsConfigPath)
    println("[db] Loaded ${ops.operations.size} operations: ${ops.operations.keys.joinToString()}")

    val sqlite = SqliteClient(config)
    SchemaInitializer(sqlite, ops).run()
    val dispatcher = RequestDispatcher(sqlite, ops)
    val server = UDSServer(config, dispatcher)

    Runtime.getRuntime().addShutdownHook(Thread {
        println("[db] Shutting down...")
        server.stop()
        sqlite.close()
        VirtualThreadPool.shutdown()
    })

    server.start()  // blocks until stop() is called
}
