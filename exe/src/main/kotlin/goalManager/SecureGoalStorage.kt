package com.windows.splanner

import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class SecureCategory(
    val id: Int,
    val name: String,
    val position: Int
)

data class SecureGoalEntry(
    val goal: Goal,
    val categoryId: Int?,
    val position: Int = 0
)

/**
 * SQL-backed repository. The public API intentionally remains stable for the
 * protected-folder UI; goal/task data is stored in normalized SQLite tables.
 */
object SecureGoalStorage {
    fun loadCategories(): List<SecureCategory> =
        SecureGoalsDatabase.connect().use { db ->
            db.prepareStatement(
                "SELECT id, name, position FROM categories ORDER BY position, id"
            ).use { statement ->
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            add(
                                SecureCategory(
                                    id = result.getInt("id"),
                                    name = result.getString("name"),
                                    position = result.getInt("position")
                                )
                            )
                        }
                    }
                }
            }
        }

    fun load(categoryId: Int? = null): List<SecureGoalEntry> =
        SecureGoalsDatabase.connect().use { db ->
            val sql = if (categoryId == null) {
                "SELECT id, category_id, title, description, deadline, deadline_time, state, position FROM goals WHERE category_id IS NULL ORDER BY position, id"
            } else {
                "SELECT id, category_id, title, description, deadline, deadline_time, state, position FROM goals WHERE category_id = ? ORDER BY position, id"
            }
            db.prepareStatement(sql).use { statement ->
                if (categoryId != null) statement.setInt(1, categoryId)
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            val goalId = result.getInt("id")
                            val tasks = loadTasks(db, goalId)
                            val goal = Goal(
                                id = goalId,
                                title = result.getString("title"),
                                description = result.getString("description") ?: "",
                                deadline = result.getString("deadline")?.let(LocalDate::parse),
                                deadlineTime = result.getString("deadline_time")?.let(LocalTime::parse),
                                state = result.getInt("state"),
                                tasks = tasks
                            )
                            val category = result.getInt("category_id").let {
                                if (result.wasNull()) null else it
                            }
                            add(SecureGoalEntry(goal, category, result.getInt("position")))
                        }
                    }
                }
            }
        }

    private fun loadTasks(db: Connection, goalId: Int): List<GoalTask> =
        db.prepareStatement(
            """
            SELECT id, title, description, completed, deadline, deadline_time, completed_at
            FROM tasks WHERE goal_id = ? ORDER BY position, id
            """.trimIndent()
        ).use { statement ->
            statement.setInt(1, goalId)
            statement.executeQuery().use { result ->
                buildList {
                    while (result.next()) {
                        add(
                            GoalTask(
                                id = result.getInt("id"),
                                title = result.getString("title"),
                                description = result.getString("description") ?: "",
                                completed = result.getInt("completed") != 0,
                                deadline = result.getString("deadline")?.let(LocalDate::parse),
                                deadlineTime = result.getString("deadline_time")?.let(LocalTime::parse),
                                completedAt = result.getString("completed_at")?.let(LocalDateTime::parse)
                            )
                        )
                    }
                }
            }
        }

    fun save(goal: Goal, categoryId: Int?) {
        SecureGoalsDatabase.connect().use { db ->
            db.autoCommit = false
            try {
                val position = db.prepareStatement(
                    "SELECT position FROM goals WHERE id = ?"
                ).use { statement ->
                    statement.setInt(1, goal.id)
                    statement.executeQuery().use { result ->
                        if (result.next()) result.getInt(1) else {
                            db.prepareStatement(
                                "SELECT COALESCE(MAX(position), -1) + 1 FROM goals WHERE category_id IS ?"
                            ).use { next ->
                                next.setObject(1, categoryId)
                                next.executeQuery().use { rs -> rs.next(); rs.getInt(1) }
                            }
                        }
                    }
                }

                db.prepareStatement(
                    """
                    INSERT INTO goals(id, category_id, title, description, deadline, deadline_time, state, position)
                    VALUES(?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT(id) DO UPDATE SET
                        category_id=excluded.category_id,
                        title=excluded.title,
                        description=excluded.description,
                        deadline=excluded.deadline,
                        deadline_time=excluded.deadline_time,
                        state=excluded.state,
                        position=excluded.position
                    """.trimIndent()
                ).use { statement ->
                    statement.setInt(1, goal.id)
                    statement.setObject(2, categoryId)
                    statement.setString(3, goal.title)
                    statement.setString(4, goal.description)
                    statement.setString(5, goal.deadline?.toString())
                    statement.setString(6, goal.deadlineTime?.toString())
                    statement.setInt(7, goal.state)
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
                    ) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)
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
                        statement.setString(8, task.completedAt?.toString())
                        statement.setInt(9, index)
                        statement.addBatch()
                    }
                    statement.executeBatch()
                }
                db.commit()
            } catch (error: Throwable) {
                db.rollback()
                throw error
            } finally {
                db.autoCommit = true
            }
        }
    }

    fun reorder(categoryId: Int?, orderedGoalIds: List<Int>) {
        SecureGoalsDatabase.connect().use { db ->
            db.autoCommit = false
            try {
                db.prepareStatement(
                    "UPDATE goals SET position = ? WHERE id = ? AND category_id IS ?"
                ).use { statement ->
                    orderedGoalIds.forEachIndexed { index, goalId ->
                        statement.setInt(1, index)
                        statement.setInt(2, goalId)
                        statement.setObject(3, categoryId)
                        statement.addBatch()
                    }
                    statement.executeBatch()
                }
                db.commit()
            } catch (error: Throwable) {
                db.rollback()
                throw error
            } finally {
                db.autoCommit = true
            }
        }
    }

    fun delete(goalId: Int) {
        SecureGoalsDatabase.connect().use { db ->
            db.prepareStatement("DELETE FROM goals WHERE id = ?").use { statement ->
                statement.setInt(1, goalId)
                statement.executeUpdate()
            }
        }
    }

    fun createCategory(name: String) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Название категории не может быть пустым." }
        SecureGoalsDatabase.connect().use { db ->
            db.prepareStatement(
                "INSERT INTO categories(name, position) VALUES(?, (SELECT COALESCE(MAX(position), -1) + 1 FROM categories))"
            ).use { statement ->
                statement.setString(1, trimmed)
                statement.executeUpdate()
            }
        }
    }

    fun deleteCategory(categoryId: Int) {
        SecureGoalsDatabase.connect().use { db ->
            db.prepareStatement("DELETE FROM categories WHERE id = ?").use { statement ->
                statement.setInt(1, categoryId)
                statement.executeUpdate()
            }
        }
    }

    fun nextGoalId(): Int =
        SecureGoalsDatabase.connect().use { db ->
            db.createStatement().use { statement ->
                statement.executeQuery("SELECT COALESCE(MAX(id), 0) + 1 FROM goals").use { result ->
                    result.next()
                    result.getInt(1)
                }
            }
        }
}
