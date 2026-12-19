package com.windows.splanner

import java.time.LocalDateTime

data class AppNotification(
    val id: Long,
    val eventKey: String,
    val title: String,
    val message: String,
    val type: String,
    val goalId: Int?,
    val taskId: Int?,
    val createdAt: LocalDateTime,
    val isRead: Boolean
)

object NotificationStorage {
    private val lock = Any()

    fun add(
        eventKey: String,
        title: String,
        message: String,
        type: String = "system",
        goalId: Int? = null,
        taskId: Int? = null
    ): Long? = synchronized(lock) {
        NotificationDatabase.connect().use { db ->
            val inserted = db.prepareStatement(
                """
                INSERT OR IGNORE INTO notifications(
                    event_key, title, message, type, goal_id, task_id
                ) VALUES (?, ?, ?, ?, ?, ?)
                """.trimIndent()
            ).use { statement ->
                statement.setString(1, eventKey)
                statement.setString(2, title)
                statement.setString(3, message)
                statement.setString(4, type)
                if (goalId == null) statement.setNull(5, java.sql.Types.INTEGER)
                else statement.setInt(5, goalId)
                if (taskId == null) statement.setNull(6, java.sql.Types.INTEGER)
                else statement.setInt(6, taskId)
                statement.executeUpdate()
            }

            db.prepareStatement(
                "SELECT id, is_posted FROM notifications WHERE event_key = ?"
            ).use { statement ->
                statement.setString(1, eventKey)
                statement.executeQuery().use { result ->
                    if (result.next() && result.getInt("is_posted") == 0) {
                        result.getLong("id")
                    } else {
                        null
                    }
                }
            }
        }
    }

    fun load(limit: Int = 200): List<AppNotification> =
        NotificationDatabase.connect().use { db ->
            db.prepareStatement(
                """
                SELECT id, event_key, title, message, type, goal_id, task_id, created_at, is_read
                FROM notifications
                ORDER BY datetime(created_at) DESC, id DESC
                LIMIT ?
                """.trimIndent()
            ).use { statement ->
                statement.setInt(1, limit.coerceIn(1, 1000))
                statement.executeQuery().use { result ->
                    buildList {
                        while (result.next()) {
                            add(
                                AppNotification(
                                    id = result.getLong("id"),
                                    eventKey = result.getString("event_key"),
                                    title = result.getString("title"),
                                    message = result.getString("message"),
                                    type = result.getString("type"),
                                    goalId = result.getInt("goal_id").let {
                                        if (result.wasNull()) null else it
                                    },
                                    taskId = result.getInt("task_id").let {
                                        if (result.wasNull()) null else it
                                    },
                                    createdAt = LocalDateTime.parse(
                                        result.getString("created_at").replace(' ', 'T')
                                    ),
                                    isRead = result.getInt("is_read") != 0
                                )
                            )
                        }
                    }
                }
            }
        }

    fun find(id: Long): AppNotification? =
        NotificationDatabase.connect().use { db ->
            db.prepareStatement(
                """
                SELECT id, event_key, title, message, type, goal_id, task_id, created_at, is_read
                FROM notifications
                WHERE id = ?
                """.trimIndent()
            ).use { statement ->
                statement.setLong(1, id)
                statement.executeQuery().use { result ->
                    if (result.next()) {
                        AppNotification(
                            id = result.getLong("id"),
                            eventKey = result.getString("event_key"),
                            title = result.getString("title"),
                            message = result.getString("message"),
                            type = result.getString("type"),
                            goalId = result.getInt("goal_id").let {
                                if (result.wasNull()) null else it
                            },
                            taskId = result.getInt("task_id").let {
                                if (result.wasNull()) null else it
                            },
                            createdAt = LocalDateTime.parse(
                                result.getString("created_at").replace(' ', 'T')
                            ),
                            isRead = result.getInt("is_read") != 0
                        )
                    } else {
                        null
                    }
                }
            }
        }

    fun unreadCount(): Int =
        NotificationDatabase.connect().use { db ->
            db.createStatement().use { statement ->
                statement.executeQuery(
                    "SELECT COUNT(*) FROM notifications WHERE is_read = 0"
                ).use { result ->
                    result.next()
                    result.getInt(1)
                }
            }
        }

    fun markPosted(id: Long) {
        NotificationDatabase.connect().use { db ->
            db.prepareStatement("UPDATE notifications SET is_posted = 1 WHERE id = ?").use {
                it.setLong(1, id)
                it.executeUpdate()
            }
        }
    }

    fun markRead(id: Long) = updateRead("UPDATE notifications SET is_read = 1 WHERE id = ?", id)

    fun markAllRead() {
        NotificationDatabase.connect().use { db ->
            db.createStatement().use {
                it.executeUpdate("UPDATE notifications SET is_read = 1 WHERE is_read = 0")
            }
        }
    }

    fun delete(id: Long) {
        NotificationDatabase.connect().use { db ->
            db.prepareStatement("DELETE FROM notifications WHERE id = ?").use {
                it.setLong(1, id)
                it.executeUpdate()
            }
        }
    }

    fun clear() {
        NotificationDatabase.connect().use { db ->
            db.createStatement().use { it.executeUpdate("DELETE FROM notifications") }
        }
    }

    private fun updateRead(sql: String, id: Long) {
        NotificationDatabase.connect().use { db ->
            db.prepareStatement(sql).use {
                it.setLong(1, id)
                it.executeUpdate()
            }
        }
    }
}
