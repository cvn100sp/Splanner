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
        val today = LocalDate.now()
        val now = LocalDateTime.now()

        GoalStorage.load().forEach { goal ->
            if (goal.state == GoalState.COMPLETED || goal.state == GoalState.CANCELLED) return@forEach

            goal.deadline?.let { deadline ->
                when {
                    deadline.isBefore(today) -> post_notification(
                        goal.id, "Цель просрочена", goal.title,
                        type = "goal_overdue",
                        eventKey = "goal_overdue:${goal.id}:$deadline"
                    )
                    deadline == today -> post_notification(
                        goal.id, "Срок цели истекает сегодня", goal.title,
                        type = "goal_deadline",
                        eventKey = "goal_deadline:${goal.id}:$deadline"
                    )
                }
            }

            goal.tasks.filter { !it.completed && it.deadline != null }.forEach { task ->
                val deadline = task.deadline!!
                val deadlineAt = deadline.atTime(task.deadlineTime ?: java.time.LocalTime.of(12, 0))
                val type = when {
                    deadlineAt < now -> "task_overdue"
                    deadline == today -> "task_due_today"
                    deadline == today.plusDays(1) -> "task_due_tomorrow"
                    else -> null
                } ?: return@forEach

                val title = when (type) {
                    "task_overdue" -> "Задача просрочена"
                    "task_due_today" -> "Срок задачи сегодня"
                    else -> "Срок задачи завтра"
                }
                post_notification(
                    id = task.id,
                    title = title,
                    notifyData = "${goal.title}: ${task.title}",
                    type = type,
                    goalId = goal.id,
                    taskId = task.id,
                    eventKey = "$type:${goal.id}:${task.id}:$deadline"
                )
            }
        }
    }
}
