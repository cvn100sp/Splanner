package com.windows.splanner

import com.notification4J.NotificationClickListener
import com.notification4J.NotificationManager
import java.awt.EventQueue
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object notifySend {
    private var initialized = false

    fun initialize() {
        if (initialized) return
        if (!System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) return

        NotificationManager.init("Splanner", "com.windows.splanner")
        NotificationManager.listener = object : NotificationClickListener {
            override fun onNotificationClicked(identifier: Int) {
                dispatchNotificationAction(identifier, null)
            }

            override fun onNotificationActionClicked(identifier: Int, index: Int) {
                dispatchNotificationAction(identifier, index)
            }
        }
        initialized = true
    }

    private fun dispatchNotificationAction(identifier: Int, actionIndex: Int?) {
        EventQueue.invokeLater {
            val notification = NotificationStorage.find(identifier.toLong()) ?: return@invokeLater

            when (actionIndex) {
                null -> notification.goalId?.let(::openGoal)
                0 -> {
                    if (notification.taskId != null) {
                        completeTask(notification.goalId, notification.taskId)
                    } else {
                        notification.goalId?.let(::openGoal)
                    }
                }
                1 -> {
                    if (notification.taskId != null) {
                        postponeTask(notification.goalId, notification.taskId)
                    }
                }
            }

            NotificationStorage.markRead(notification.id)
        }
    }

    private fun openGoal(goalId: Int) {
        notificationOpenHandler?.invoke(goalId) ?: openGoalFromNotification(goalId)
    }

    private fun completeTask(goalId: Int?, taskId: Int) {
        if (goalId == null) return

        val goal = GoalStorage.load().firstOrNull { it.id == goalId } ?: run {
            showMessage("Связанная цель больше не существует")
            return
        }
        val task = goal.tasks.firstOrNull { it.id == taskId } ?: run {
            showMessage("Связанная задача больше не существует")
            return
        }
        if (task.completed) {
            showMessage("Задача уже выполнена")
            return
        }

        val taskIndex = goal.tasks.indexOf(task)
        if (taskIndex > 0 && !goal.tasks[taskIndex - 1].completed) {
            showMessage("Сначала выполните предыдущую задачу")
            return
        }

        val updatedTasks = goal.tasks.map {
            if (it.id == taskId) {
                it.copy(completed = true, completedAt = LocalDateTime.now())
            } else {
                it
            }
        }
        val allDone = updatedTasks.isNotEmpty() && updatedTasks.all { it.completed }
        saveGoal(
            goal.copy(
                tasks = updatedTasks,
                state = when {
                    allDone -> GoalState.COMPLETED
                    goal.state == GoalState.PAUSED -> GoalState.PAUSED
                    else -> GoalState.IN_PROGRESS
                }
            ),
            1
        )
        goalsRefreshKey++
        showMessage("Задача отмечена выполненной")
    }

    private fun postponeTask(goalId: Int?, taskId: Int) {
        if (goalId == null) return

        val goal = GoalStorage.load().firstOrNull { it.id == goalId } ?: run {
            showMessage("Связанная цель больше не существует")
            return
        }
        val taskIndex = goal.tasks.indexOfFirst { it.id == taskId }
        val task = goal.tasks.getOrNull(taskIndex) ?: run {
            showMessage("Связанная задача больше не существует")
            return
        }
        if (task.completed) {
            showMessage("Нельзя перенести уже выполненную задачу")
            return
        }

        val today = LocalDate.now()
        val newDeadline = maxOf(task.deadline ?: today, today).plusDays(1)
        val newDateTime = newDeadline.atTime(task.deadlineTime ?: LocalTime.of(12, 0))
        fun dateTime(date: LocalDate?, time: LocalTime?): LocalDateTime? =
            date?.atTime(time ?: LocalTime.of(12, 0))

        val previousDeadline = goal.tasks.getOrNull(taskIndex - 1)
            ?.let { dateTime(it.deadline, it.deadlineTime) }
        val nextDeadline = goal.tasks.getOrNull(taskIndex + 1)
            ?.let { dateTime(it.deadline, it.deadlineTime) }
        val goalDeadline = dateTime(goal.deadline, goal.deadlineTime)

        when {
            previousDeadline != null && newDateTime <= previousDeadline -> {
                showMessage("Нельзя нарушать последовательность сроков задач")
                return
            }
            nextDeadline != null && newDateTime >= nextDeadline -> {
                showMessage("Следующая задача должна иметь более поздний срок")
                return
            }
            goalDeadline != null && newDateTime > goalDeadline -> {
                showMessage("Новый срок задачи превышает срок цели")
                return
            }
        }

        saveGoal(
            goal.copy(
                tasks = goal.tasks.map {
                    if (it.id == taskId) it.copy(deadline = newDeadline) else it
                }
            ),
            1
        )
        goalsRefreshKey++
        showMessage("Срок задачи перенесён на $newDeadline")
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
        if (SettingsProvider.getProperty("notifications") == 0) return
        initialize()
        if (!initialized) return

        val notificationId = NotificationStorage.add(
            eventKey = eventKey,
            title = title,
            message = notifyData,
            type = type,
            goalId = goalId,
            taskId = taskId
        ) ?: return

        val actions = if (taskId != null) {
            arrayOf("Выполнить", "Отложить на 1 день")
        } else {
            arrayOf("Открыть цель")
        }
        NotificationManager.getInstance().postNotification(
            title,
            notifyData,
            notificationId.toInt(),
            actions
        )
        NotificationStorage.markPosted(notificationId)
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
                val deadlineAt = deadline.atTime(task.deadlineTime ?: LocalTime.of(12, 0))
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
