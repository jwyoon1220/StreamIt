package io.github.jwyoon1220.streamit.db

import java.sql.Connection
import java.sql.DriverManager
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Thread-safe SQLite client.
 *
 * SQLite allows multiple readers concurrently in WAL mode, but only one writer at a time.
 * A single Connection is used here — SQLite's own internal locking handles concurrency
 * within one process, and all writes are serialized through [lock].
 *
 * WAL mode is activated on startup for better read/write concurrency.
 */
class SqliteClient(config: DbConfig) : AutoCloseable {

    private val connection: Connection = DriverManager.getConnection("jdbc:sqlite:${config.dbPath}")
    private val lock = ReentrantLock()

    init {
        connection.createStatement().use { it.execute("PRAGMA journal_mode=WAL") }
        connection.createStatement().use { it.execute("PRAGMA foreign_keys=ON") }
    }

    /** Executes a SELECT and returns all rows as a list of column-name → value maps. */
    fun query(sql: String, params: List<Any?> = emptyList()): List<Map<String, Any?>> = lock.withLock {
        connection.prepareStatement(sql).use { stmt ->
            params.forEachIndexed { i, v -> stmt.setObject(i + 1, v) }
            val rs = stmt.executeQuery()
            val meta = rs.metaData
            val cols = (1..meta.columnCount).map { meta.getColumnName(it) }
            buildList {
                while (rs.next()) add(cols.associateWith { rs.getObject(it) })
            }
        }
    }

    /** Executes an INSERT/UPDATE/DELETE and returns the number of affected rows. */
    fun execute(sql: String, params: List<Any?> = emptyList()): Int = lock.withLock {
        connection.prepareStatement(sql).use { stmt ->
            params.forEachIndexed { i, v -> stmt.setObject(i + 1, v) }
            stmt.executeUpdate()
        }
    }

    override fun close() = connection.close()
}
