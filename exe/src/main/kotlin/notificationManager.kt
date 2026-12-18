package com.windows.splanner

import com.notification4J.NotificationManager
import java.time.LocalDate
import java.time.LocalDateTime

object notifySend {
    private var initialized = false

    fun initialize() {
        if (initialized) return
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) return
        NotificationManager.init("Splanner", "com.windows.splanner")
        initialized = true
    }

    fun post_notification(
        id: Int,
        title: String,
        notifyData: String,
        type: String = "goal_deadline",
        goalId: Int? = id,
        taskId: Int? = null,
        eventKey: String = "$type:$id:${LocalDate.now()}"
    ) {
        NotificationStorage.add(
            eventKey = eventKey,
            title = title,
            message = notifyData,
            type = type,
            goalId = goalId,
            taskId = taskId
        )

        if (SettingsProvider.getProperty("notifications") == 0) return
        initialize()
        if (!initialized) return

        NotificationManager.getInstance().postNotification(title, notifyData, id)
    }

    fun post_all() {
        val events = GoalStorage.load()
        val today = LocalDate.now()

        for (goal in events) {
            val deadline = goal.deadline ?: continue
            when {
                today > deadline -> post_notification(
                    goal.id,
                    "Цель просрочена",
                    goal.title,
                    type = "goal_overdue",
                    eventKey = "goal_overdue:${goal.id}:$deadline"
                )
                today == deadline -> post_notification(
                    goal.id,
                    "Срок цели истекает сегодня",
                    goal.title,
                    type = "goal_deadline",
                    eventKey = "goal_deadline:${goal.id}:$deadline"
                )
            }
        }
    }
}
