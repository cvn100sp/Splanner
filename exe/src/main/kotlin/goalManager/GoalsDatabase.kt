package com.windows.splanner

import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.time.LocalDate
import java.time.LocalTime

/**
 * Единое хранилище обычных целей.
 *
 * storage_type:
 * 1 — активные, 2 — архив, 3 — корзина.
 * Защищённые цели в эту базу не записываются.
 */
object GoalsDatabase {
    private const val ACTIVE = 1
    private const val ARCHIVE = 2
    private const val TRASH = 3

    private val lock = Any()
    private val databaseFile = File(sandboxDir, "goals.db")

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
                        CREATE TABLE IF NOT EXISTS goals (
                            id INTEGER PRIMARY KEY,
                            title TEXT NOT NULL,
                            description TEXT NOT NULL DEFAULT '',
                            deadline TEXT,
                            deadline_time TEXT,
                            state INTEGER NOT NULL,
                            position INTEGER NOT NULL DEFAULT 0,
                            storage_type INTEGER NOT NULL
                                CHECK (storage_type IN (1, 2, 3))
                        )
                        """.trimIndent()
                    )
                    // Безопасное обновление существующей базы без удаления пользовательских данных.
                    val goalColumns = statement.executeQuery("PRAGMA table_info(goals)").use { rs ->
                        buildSet {
                            while (rs.next()) add(rs.getString("name"))
                        }
                    }
                    if ("position" !in goalColumns) {
                        statement.executeUpdate(
                            "ALTER TABLE goals ADD COLUMN position INTEGER NOT NULL DEFAULT 0"
                        )
                        statement.executeUpdate(
                            """
                            UPDATE goals
                            SET position = (
                                SELECT COUNT(*) - 1
                                FROM goals AS previous
                                WHERE previous.storage_type = goals.storage_type
                                  AND previous.rowid <= goals.rowid
                            )
                            """.trimIndent()
                        )
                    }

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
                            position INTEGER NOT NULL,
                            PRIMARY KEY (goal_id, id),
                            FOREIGN KEY (goal_id) REFERENCES goals(id)
                                ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )

                    val taskColumns = statement.executeQuery("PRAGMA table_info(tasks)").use { rs ->
                        buildSet {
                            while (rs.next()) add(rs.getString("name"))
                        }
                    }
                    if ("completed_at" !in taskColumns) {
                        statement.executeUpdate("ALTER TABLE tasks ADD COLUMN completed_at TEXT")
                        db.prepareStatement(
                            "UPDATE tasks SET completed_at = ? WHERE completed = 1 AND completed_at IS NULL"
                        ).use { migration ->
                            migration.setString(1, java.time.LocalDateTime.now().toString())
                            migration.executeUpdate()
                        }
                    }
                    if ("position" !in taskColumns) {
                        statement.executeUpdate(
                            "ALTER TABLE tasks ADD COLUMN position INTEGER NOT NULL DEFAULT 0"
                        )
                        statement.executeUpdate(
                            """
                            UPDATE tasks
                            SET position = (
                                SELECT COUNT(*) - 1
                                FROM tasks AS previous
                                WHERE previous.goal_id = tasks.goal_id
                                  AND previous.rowid <= tasks.rowid
                            )
                            """.trimIndent()
                        )
                    }
                }

                db.createStatement().use {
                    it.execute("PRAGMA user_version = 2")
                }
            }

            initialized = true
        }
    }

    fun connect(): Connection {
        initialize()
        return rawConnect()
    }


    fun load(storageType: Int): List<Goal> {
        requireStorageType(storageType)

        connect().use { db ->
            val goals = mutableListOf<Goal>()

            db.prepareStatement(
                """
                SELECT id, title, description, deadline, deadline_time, state
                FROM goals
                WHERE storage_type = ?
                ORDER BY position, id
                """.trimIndent()
            ).use { statement ->
                statement.setInt(1, storageType)
                statement.executeQuery().use { result ->
                    while (result.next()) {
                        val id = result.getInt("id")
                        goals += Goal(
                            id = id,
                            title = result.getString("title"),
                            description = result.getString("description"),
                            deadline = result.getString("deadline")?.let(LocalDate::parse),
                            deadlineTime = result.getString("deadline_time")?.let(LocalTime::parse),
                            state = result.getInt("state"),
                            tasks = loadTasks(db, id)
                        )
                    }
                }
            }

            return goals
        }
    }

    private fun loadTasks(db: Connection, goalId: Int): List<GoalTask> {
        val tasks = mutableListOf<GoalTask>()

        db.prepareStatement(
            """
            SELECT id, title, description, completed, deadline, deadline_time, completed_at
            FROM tasks
            WHERE goal_id = ?
            ORDER BY position
            """.trimIndent()
        ).use { statement ->
            statement.setInt(1, goalId)
            statement.executeQuery().use { result ->
                while (result.next()) {
                    tasks += GoalTask(
                        id = result.getInt("id"),
                        title = result.getString("title"),
                        description = result.getString("description"),
                        completed = result.getInt("completed") != 0,
                        deadline = result.getString("deadline")?.let(LocalDate::parse),
                        deadlineTime = result.getString("deadline_time")?.let(LocalTime::parse),
                        completedAt = result.getString("completed_at")?.let(java.time.LocalDateTime::parse)
                    )
                }
            }
        }

        return tasks
    }

    fun save(storageType: Int, goals: List<Goal>) {
        requireStorageType(storageType)

        connect().use { db ->
            db.autoCommit = false
            try {
                db.prepareStatement(
                    "DELETE FROM goals WHERE storage_type = ?"
                ).use { statement ->
                    statement.setInt(1, storageType)
                    statement.executeUpdate()
                }

                goals.forEachIndexed { index, goal ->
                    insertGoal(db, goal, storageType, index)
                }

                db.commit()
            } catch (e: Exception) {
                db.rollback()
                throw e
            } finally {
                db.autoCommit = true
            }
        }
        WindowsSearchIndex.sync()
    }

    private fun insertGoal(
        db: Connection,
        goal: Goal,
        storageType: Int,
        position: Int
    ) {

        db.prepareStatement(
            """
            INSERT INTO goals(
                id, title, description, deadline, deadline_time, state, storage_type, position
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                title = excluded.title,
                description = excluded.description,
                deadline = excluded.deadline,
                deadline_time = excluded.deadline_time,
                state = excluded.state,
                storage_type = excluded.storage_type,
                position = excluded.position
            """.trimIndent()
        ).use { statement ->
            statement.setInt(1, goal.id)
            statement.setString(2, goal.title)
            statement.setString(3, goal.description)
            statement.setString(4, goal.deadline?.toString())
            statement.setString(5, goal.deadlineTime?.toString())
            statement.setInt(6, goal.state)
            statement.setInt(7, storageType)
            statement.setInt(8, position)
            statement.executeUpdate()
        }

        db.prepareStatement("DELETE FROM tasks WHERE goal_id = ?").use { statement ->
            statement.setInt(1, goal.id)
            statement.executeUpdate()
        }

        db.prepareStatement(
            """
            INSERT INTO tasks(
                goal_id, id, title, description, completed,
                deadline, deadline_time, completed_at, position
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        ).use { statement ->
            goal.tasks.forEachIndexed { index, task ->
                statement.setInt(1, goal.id)
                statement.setInt(2, task.id)
                statement.setString(3, task.title)
                statement.setString(4, task.description)
                statement.setInt(5, if (task.completed) 1 else 0)
                statement.setString(6, task.deadline?.toString())
                statement.setString(7, task.deadlineTime?.toString())
                statement.setString(8, if (task.completed) (task.completedAt ?: java.time.LocalDateTime.now()).toString() else null)
                statement.setInt(9, index)
                statement.addBatch()
            }
            statement.executeBatch()
        }
    }


    fun move(id: Int, from: Int, to: Int) {
        requireStorageType(from)
        requireStorageType(to)

        connect().use { db ->
            db.prepareStatement(
                """
                UPDATE goals
                SET storage_type = ?,
                    position = COALESCE(
                        (SELECT MAX(position) + 1 FROM goals WHERE storage_type = ?),
                        0
                    )
                WHERE id = ? AND storage_type = ?
                """.trimIndent()
            ).use { statement ->
                statement.setInt(1, to)
                statement.setInt(2, to)
                statement.setInt(3, id)
                statement.setInt(4, from)
                statement.executeUpdate()
            }
        }
        WindowsSearchIndex.sync()
    }

    fun moveAll(from: Int, to: Int) {
        requireStorageType(from)
        requireStorageType(to)

        connect().use { db ->
            db.prepareStatement(
                """
                UPDATE goals
                SET storage_type = ?,
                    position = position + COALESCE(
                        (SELECT MAX(position) + 1 FROM goals WHERE storage_type = ?),
                        0
                    )
                WHERE storage_type = ?
                """.trimIndent()
            ).use { statement ->
                statement.setInt(1, to)
                statement.setInt(2, to)
                statement.setInt(3, from)
                statement.executeUpdate()
            }
        }
        WindowsSearchIndex.sync()
    }

    fun delete(id: Int, storageType: Int) {
        requireStorageType(storageType)

        connect().use { db ->
            db.prepareStatement(
                "DELETE FROM goals WHERE id = ? AND storage_type = ?"
            ).use { statement ->
                statement.setInt(1, id)
                statement.setInt(2, storageType)
                statement.executeUpdate()
            }
        }
        WindowsSearchIndex.sync()
    }

    fun clear(storageType: Int) {
        requireStorageType(storageType)

        connect().use { db ->
            db.prepareStatement(
                "DELETE FROM goals WHERE storage_type = ?"
            ).use { statement ->
                statement.setInt(1, storageType)
                statement.executeUpdate()
            }
        }
        WindowsSearchIndex.sync()
    }

    fun nextId(): Int =
        connect().use { db ->
            db.createStatement().use { statement ->
                statement.executeQuery("SELECT COALESCE(MAX(id), 0) + 1 FROM goals").use {
                    it.next()
                    it.getInt(1)
                }
            }
        }

    private fun requireStorageType(storageType: Int) {
        require(storageType in ACTIVE..TRASH) {
            "Неизвестный тип хранилища: $storageType"
        }
    }
}
