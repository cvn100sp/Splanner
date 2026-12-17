package com.windows.splanner

import java.io.File
import java.sql.Connection
import java.sql.DriverManager

/**
 * Отдельное хранилище защищённых целей.
 *
 * База не связана с goals.db: её таблицы и идентификаторы независимы.
 * category_id = NULL означает категорию «Без категории».
 *
 * ВАЖНО: на этом этапе SQLite ещё не зашифрована.
 * До подключения шифрования не следует считать данные защищёнными от
 * чтения пользователем, имеющим доступ к файлу базы.
 */
object SecureGoalsDatabase {
    private val lock = Any()
    private val databaseFile = File(sandboxDir, "secureGoals.db")

    @Volatile
    private var initialized = false

    private fun rawConnect(): Connection =
        DriverManager.getConnection("jdbc:sqlite:${databaseFile.absolutePath}").also { db ->
            db.createStatement().use { statement ->
                statement.execute("PRAGMA foreign_keys = ON")
                statement.execute("PRAGMA busy_timeout = 5000")
            }
        }

    fun initialize() {
        synchronized(lock) {
            if (initialized) return

            databaseFile.parentFile?.mkdirs()
            Class.forName("org.sqlite.JDBC")

            rawConnect().use { db ->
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
                            position INTEGER NOT NULL DEFAULT 0,
                            PRIMARY KEY (goal_id, id),
                            FOREIGN KEY (goal_id) REFERENCES goals(id)
                                ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )

                    statement.executeUpdate(
                        "CREATE INDEX IF NOT EXISTS idx_secure_goals_category_position ON goals(category_id, position)"
                    )
                    statement.executeUpdate(
                        "CREATE INDEX IF NOT EXISTS idx_secure_tasks_goal_position ON tasks(goal_id, position)"
                    )
                }

                db.createStatement().use { statement ->
                    statement.execute("PRAGMA user_version = 1")
                }
            }

            initialized = true
        }
    }

    fun connect(): Connection {
        initialize()
        return rawConnect()
    }

    fun databasePath(): String = databaseFile.absolutePath
}
