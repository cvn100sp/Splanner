package com.windows.splanner

import org.sqlite.mc.SQLiteMCSqlCipherConfig
import java.io.File
import java.sql.Connection
import java.sql.DriverManager

/**
 * SQLCipher-v4-compatible encrypted SQLite database.
 *
 * The native engine is SQLite3MultipleCiphers in SQLCipher compatibility mode.
 * Every connection receives the DPAPI-unwrapped random 256-bit key.
 */
object SecureGoalsDatabase {
    private val lock = Any()
    private val databaseFile get() = File(sandboxDir, "protected_goals.db")
    @Volatile private var initialized = false

    private fun openWithKey(key: ByteArray): Connection {
        val config = SQLiteMCSqlCipherConfig.getV4Defaults()
            .withRawUnsaltedKey(key)
            .build()

        return DriverManager.getConnection(
            "jdbc:sqlite:${databaseFile.absolutePath}",
            config.toProperties()
        ).also { db ->
            db.createStatement().use { statement ->
                statement.execute("PRAGMA foreign_keys = ON")
                statement.execute("PRAGMA busy_timeout = 5000")
            }
        }
    }

    fun initialize() {
        synchronized(lock) {
            if (initialized) return
            databaseFile.parentFile?.mkdirs()
            Class.forName("org.sqlite.JDBC")

            val key = EncryptedSecureStore.requireDatabaseKey()
            openWithKey(key).use { db ->
                db.createStatement().use { statement ->
                    statement.execute("PRAGMA journal_mode = WAL")
                    statement.executeUpdate(
                        """
                        CREATE TABLE IF NOT EXISTS categories (
                            id INTEGER PRIMARY KEY AUTOINCREMENT,
                            name TEXT NOT NULL COLLATE NOCASE UNIQUE,
                            position INTEGER NOT NULL DEFAULT 0
                        )
                        """.trimIndent()
                    )
                    statement.executeUpdate(
                        """
                        CREATE TABLE IF NOT EXISTS goals (
                            id INTEGER PRIMARY KEY,
                            category_id INTEGER,
                            title TEXT NOT NULL,
                            description TEXT NOT NULL DEFAULT '',
                            deadline TEXT,
                            deadline_time TEXT,
                            state INTEGER NOT NULL,
                            position INTEGER NOT NULL DEFAULT 0,
                            FOREIGN KEY (category_id) REFERENCES categories(id)
                                ON DELETE SET NULL
                        )
                        """.trimIndent()
                    )
                    statement.executeUpdate(
                        """
                        CREATE TABLE IF NOT EXISTS tasks (
                            goal_id INTEGER NOT NULL,
                            id INTEGER NOT NULL,
                            title TEXT NOT NULL,
                            description TEXT NOT NULL DEFAULT '',
                            completed INTEGER NOT NULL DEFAULT 0,
                            deadline TEXT,
                            deadline_time TEXT,
                            completed_at TEXT,
                            position INTEGER NOT NULL DEFAULT 0,
                            PRIMARY KEY (goal_id, id),
                            FOREIGN KEY (goal_id) REFERENCES goals(id)
                                ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                    statement.executeUpdate(
                        "CREATE INDEX IF NOT EXISTS idx_protected_goals_category_position ON goals(category_id, position)"
                    )
                    statement.executeUpdate(
                        "CREATE INDEX IF NOT EXISTS idx_protected_tasks_goal_position ON tasks(goal_id, position)"
                    )
                    statement.execute("PRAGMA user_version = 1")
                }
            }
            initialized = true
        }
    }

    fun connect(): Connection = synchronized(lock) {
        if (!initialized) initialize()
        openWithKey(EncryptedSecureStore.requireDatabaseKey())
    }

    internal fun onLock() {
        synchronized(lock) {
            initialized = false
        }
    }

    fun databasePath(): String = databaseFile.absolutePath
}
