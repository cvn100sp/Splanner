package com.windows.splanner

import java.time.LocalDate
import java.time.LocalTime

data class SecureCategory(
    val id: Int,
    val name: String,
    val position: Int
)

data class SecureGoalEntry(
    val goal: Goal,
    val categoryId: Int?
)

object SecureGoalStorage {
    fun loadCategories(): List<SecureCategory> =
        SecureGoalsDatabase.connect().use { db ->
            db.createStatement().use { st ->
                st.executeQuery(
                    "SELECT id, name, position FROM categories ORDER BY position, id"
                ).use { rs ->
                    buildList {
                        while (rs.next()) {
                            add(
                                SecureCategory(
                                    id = rs.getInt("id"),
                                    name = rs.getString("name"),
                                    position = rs.getInt("position")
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
                "SELECT id, category_id, title, description, deadline, deadline_time, state FROM goals WHERE category_id IS NULL ORDER BY position, id"
            } else {
                "SELECT id, category_id, title, description, deadline, deadline_time, state FROM goals WHERE category_id = ? ORDER BY position, id"
            }
            db.prepareStatement(sql).use { st ->
                if (categoryId != null) st.setInt(1, categoryId)
                st.executeQuery().use { rs ->
                    buildList {
                        while (rs.next()) {
                            val id = rs.getInt("id")
                            add(
                                SecureGoalEntry(
                                    goal = Goal(
                                        id = id,
                                        title = rs.getString("title"),
                                        description = rs.getString("description"),
                                        deadline = rs.getString("deadline")?.let(LocalDate::parse),
                                        deadlineTime = rs.getString("deadline_time")?.let(LocalTime::parse),
                                        state = rs.getInt("state"),
                                        tasks = loadTasks(db, id)
                                    ),
                                    categoryId = rs.getInt("category_id").let {
                                        if (rs.wasNull()) null else it
                                    }
                                )
                            )
                        }
                    }
                }
            }
        }

    private fun loadTasks(db: java.sql.Connection, goalId: Int): List<GoalTask> {
        db.prepareStatement(
            "SELECT id, title, description, completed, deadline, deadline_time FROM tasks WHERE goal_id = ? ORDER BY position"
        ).use { st ->
            st.setInt(1, goalId)
            st.executeQuery().use { rs ->
                return buildList {
                    while (rs.next()) {
                        add(
                            GoalTask(
                                id = rs.getInt("id"),
                                title = rs.getString("title"),
                                description = rs.getString("description"),
                                completed = rs.getInt("completed") != 0,
                                deadline = rs.getString("deadline")?.let(LocalDate::parse),
                                deadlineTime = rs.getString("deadline_time")?.let(LocalTime::parse)
                            )
                        )
                    }
                }
            }
        }
    }

    fun save(goal: Goal, categoryId: Int?) {
        SecureGoalsDatabase.connect().use { db ->
            db.autoCommit = false
            try {
                db.prepareStatement(
                    """
                    INSERT INTO goals(id, category_id, title, description, deadline, deadline_time, state, position)
                    VALUES (?, ?, ?, ?, ?, ?, ?, COALESCE((SELECT position FROM goals WHERE id = ?), 0))
                    ON CONFLICT(id) DO UPDATE SET
                        category_id = excluded.category_id,
                        title = excluded.title,
                        description = excluded.description,
                        deadline = excluded.deadline,
                        deadline_time = excluded.deadline_time,
                        state = excluded.state
                    """.trimIndent()
                ).use { st ->
                    st.setInt(1, goal.id)
                    if (categoryId == null) st.setNull(2, java.sql.Types.INTEGER) else st.setInt(2, categoryId)
                    st.setString(3, goal.title)
                    st.setString(4, goal.description)
                    st.setString(5, goal.deadline?.toString())
                    st.setString(6, goal.deadlineTime?.toString())
                    st.setInt(7, goal.state)
                    st.setInt(8, goal.id)
                    st.executeUpdate()
                }

                db.prepareStatement("DELETE FROM tasks WHERE goal_id = ?").use { st ->
                    st.setInt(1, goal.id)
                    st.executeUpdate()
                }
                goal.tasks.forEachIndexed { index, task ->
                    db.prepareStatement(
                        """
                        INSERT INTO tasks(goal_id, id, title, description, completed, deadline, deadline_time, position)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent()
                    ).use { st ->
                        st.setInt(1, goal.id)
                        st.setInt(2, task.id)
                        st.setString(3, task.title)
                        st.setString(4, task.description)
                        st.setInt(5, if (task.completed) 1 else 0)
                        st.setString(6, task.deadline?.toString())
                        st.setString(7, task.deadlineTime?.toString())
                        st.setInt(8, index)
                        st.executeUpdate()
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
    }

    fun delete(goalId: Int) {
        SecureGoalsDatabase.connect().use { db ->
            db.prepareStatement("DELETE FROM goals WHERE id = ?").use {
                it.setInt(1, goalId)
                it.executeUpdate()
            }
        }
    }

    fun createCategory(name: String) {
        SecureGoalsDatabase.connect().use { db ->
            db.prepareStatement(
                "INSERT INTO categories(name, position) VALUES (?, (SELECT COALESCE(MAX(position) + 1, 0) FROM categories))"
            ).use {
                it.setString(1, name.trim())
                it.executeUpdate()
            }
        }
    }

    fun deleteCategory(categoryId: Int) {
        SecureGoalsDatabase.connect().use { db ->
            db.prepareStatement("DELETE FROM categories WHERE id = ?").use {
                it.setInt(1, categoryId)
                it.executeUpdate()
            }
        }
    }

    fun nextGoalId(): Int =
        SecureGoalsDatabase.connect().use { db ->
            db.createStatement().use { st ->
                st.executeQuery("SELECT COALESCE(MAX(id), 0) + 1 FROM goals").use {
                    if (it.next()) it.getInt(1) else 1
                }
            }
        }
}
