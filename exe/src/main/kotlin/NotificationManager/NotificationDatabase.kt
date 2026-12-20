package com.windows.splanner

import java.io.File
import java.sql.Connection
import java.sql.DriverManager

object NotificationDatabase {
    private val lock = Any()
    private val databaseFile = File(sandboxDir, "notifications.db")
    @Volatile private var initialized = false

    private fun rawConnect(): Connection =
        DriverManager.getConnection("jdbc:sqlite:${databaseFile.absolutePath}").also { db ->
            db.createStatement().use {
                it.execute("PRAGMA busy_timeout = 5000")
                it.execute("PRAGMA foreign_keys = ON")
            }
        }

    fun initialize() {
        synchronized(lock) {
            if (initialized) return
            databaseFile.parentFile?.mkdirs()
            Class.forName("org.sqlite.JDBC")
            rawConnect().use { connection ->
                connection.createStatement().use { statement ->
                    statement.execute("PRAGMA journal_mode = WAL")
                    statement.executeUpdate(
                        """
                        CREATE TABLE IF NOT EXISTS notifications (
                            id INTEGER PRIMARY KEY AUTOINCREMENT,
                            event_key TEXT NOT NULL UNIQUE,
                            title TEXT NOT NULL,
                            message TEXT NOT NULL,
                            type TEXT NOT NULL,
                            goal_id INTEGER,
                            task_id INTEGER,
                            created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            is_read INTEGER NOT NULL DEFAULT 0
                                CHECK (is_read IN (0, 1))
                        )
                        """.trimIndent()
                    )
                    val columns = statement.executeQuery("PRAGMA table_info(notifications)").use { result ->
                        buildSet {
                            while (result.next()) add(result.getString("name"))
                        }
                    }
                    if ("is_posted" !in columns) {
                        statement.executeUpdate(
                            "ALTER TABLE notifications ADD COLUMN is_posted INTEGER NOT NULL DEFAULT 0"
                        )
                    }
                    statement.execute("PRAGMA user_version = 2")
                }
            }
            initialized = true
        }
    }

    fun connect(): Connection {
        initialize()
        return rawConnect()
    }
}
