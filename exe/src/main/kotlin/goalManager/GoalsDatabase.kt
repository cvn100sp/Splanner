package com.windows.splanner

import kotlinx.serialization.json.Json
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
    private val json = Json { ignoreUnknownKeys = true }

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
                            storage_type INTEGER NOT NULL
                                CHECK (storage_type IN (1, 2, 3))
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
                            position INTEGER NOT NULL,
                            PRIMARY KEY (goal_id, id),
                            FOREIGN KEY (goal_id) REFERENCES goals(id)
                                ON DELETE CASCADE
                        )
                        """.trimIndent()
                    )
                }

                val version = db.createStatement().use { statement ->
                    statement.executeQuery("PRAGMA user_version").use { result ->
                        result.next()
                        result.getInt(1)
                    }
                }

                if (version == 0) {
                    migrateLegacyJson(db)
                    db.createStatement().use {
                        it.execute("PRAGMA user_version = 1")
                    }
                }
            }

            initialized = true
        }
    }

    fun connect(): Connection {
        initialize()
        return rawConnect()
    }

    private fun migrateLegacyJson(db: Connection) {
        val legacyFiles = listOf(
            "goals.json" to ACTIVE,
            "goals_archive.json" to ARCHIVE,
            "goals_trashed.json" to TRASH
        )

        db.autoCommit = false
        try {
            for ((fileName, storageType) in legacyFiles) {
                val file = File(sandboxDir, fileName)
                if (!file.exists()) continue

                val goals = try {
                    json.decodeFromString<List<Goal>>(file.readText())
                } catch (e: Exception) {
                    throw IllegalStateException(
                        "Не удалось импортировать $fileName. Исходный файл сохранён.",
                        e
                    )
                }

                goals.forEach { goal ->
                    insertGoal(db, goal, storageType, ignoreConflict = true)
                }
            }
            db.commit()
        } catch (e: Exception) {
            db.rollback()
            throw e
        } finally {
            db.autoCommit = true
        }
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
                ORDER BY rowid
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
            SELECT id, title, description, completed, deadline, deadline_time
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
                        deadlineTime = result.getString("deadline_time")?.let(LocalTime::parse)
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

                goals.forEach { goal ->
                    insertGoal(db, goal, storageType)
                }

                db.commit()
            } catch (e: Exception) {
                db.rollback()
                throw e
            } finally {
                db.autoCommit = true
            }
        }
    }

    private fun insertGoal(
        db: Connection,
        goal: Goal,
        storageType: Int,
        ignoreConflict: Boolean = false
    ) {
        val conflictClause = if (ignoreConflict) "OR IGNORE" else ""

        db.prepareStatement(
            """
            INSERT $conflictClause INTO goals(
                id, title, description, deadline, deadline_time, state, storage_type
            )
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                title = excluded.title,
                description = excluded.description,
                deadline = excluded.deadline,
                deadline_time = excluded.deadline_time,
                state = excluded.state,
                storage_type = excluded.storage_type
            """.trimIndent()
        ).use { statement ->
            statement.setInt(1, goal.id)
            statement.setString(2, goal.title)
            statement.setString(3, goal.description)
            statement.setString(4, goal.deadline?.toString())
            statement.setString(5, goal.deadlineTime?.toString())
            statement.setInt(6, goal.state)
            statement.setInt(7, storageType)
            statement.executeUpdate()
        }

        // При миграции конфликтующая запись не должна перезаписывать задачи.
        if (ignoreConflict && !goalExistsInStorage(db, goal.id, storageType)) return

        db.prepareStatement("DELETE FROM tasks WHERE goal_id = ?").use { statement ->
            statement.setInt(1, goal.id)
            statement.executeUpdate()
        }

        db.prepareStatement(
            """
            INSERT INTO tasks(
                goal_id, id, title, description, completed,
                deadline, deadline_time, position
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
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
                statement.setInt(8, index)
                statement.addBatch()
            }
            statement.executeBatch()
        }
    }

    private fun goalExistsInStorage(
        db: Connection,
        goalId: Int,
        storageType: Int
    ): Boolean =
        db.prepareStatement(
            "SELECT 1 FROM goals WHERE id = ? AND storage_type = ?"
        ).use { statement ->
            statement.setInt(1, goalId)
            statement.setInt(2, storageType)
            statement.executeQuery().use { it.next() }
        }

    fun move(id: Int, from: Int, to: Int) {
        requireStorageType(from)
        requireStorageType(to)

        connect().use { db ->
            db.prepareStatement(
                "UPDATE goals SET storage_type = ? WHERE id = ? AND storage_type = ?"
            ).use { statement ->
                statement.setInt(1, to)
                statement.setInt(2, id)
                statement.setInt(3, from)
                statement.executeUpdate()
            }
        }
    }

    fun moveAll(from: Int, to: Int) {
        requireStorageType(from)
        requireStorageType(to)

        connect().use { db ->
            db.prepareStatement(
                "UPDATE goals SET storage_type = ? WHERE storage_type = ?"
            ).use { statement ->
                statement.setInt(1, to)
                statement.setInt(2, from)
                statement.executeUpdate()
            }
        }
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
