package com.hybristools.index.db

import mu.KotlinLogging
import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager

private val logger = KotlinLogging.logger {}

class Database private constructor(val connection: Connection) : AutoCloseable {

    init {
        // Enable WAL mode for concurrent reads
        connection.createStatement().use { it.execute("PRAGMA journal_mode=WAL") }
        connection.createStatement().use { it.execute("PRAGMA foreign_keys=ON") }
        connection.createStatement().use { it.execute("PRAGMA synchronous=NORMAL") }
        connection.createStatement().use { it.execute("PRAGMA cache_size=-64000") } // 64MB
    }

    fun <T> transaction(block: (Connection) -> T): T {
        connection.autoCommit = false
        return try {
            val result = block(connection)
            connection.commit()
            result
        } catch (e: Exception) {
            connection.rollback()
            throw e
        } finally {
            connection.autoCommit = true
        }
    }

    override fun close() {
        connection.close()
        logger.info { "Database connection closed" }
    }

    companion object {
        fun open(dbPath: Path): Database {
            Files.createDirectories(dbPath.parent)
            val url = "jdbc:sqlite:${dbPath.toAbsolutePath()}"
            logger.info { "Opening database at $url" }
            val connection = DriverManager.getConnection(url)
            val db = Database(connection)
            Migrations.run(db)
            return db
        }

        fun openInMemory(): Database {
            val connection = DriverManager.getConnection("jdbc:sqlite::memory:")
            val db = Database(connection)
            Migrations.run(db)
            return db
        }
    }
}
