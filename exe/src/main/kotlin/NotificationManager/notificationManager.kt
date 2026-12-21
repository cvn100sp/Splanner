package com.windows.splanner

import com.notification4J.NotificationClickListener
import com.notification4J.NotificationManager
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.win32.StdCallLibrary
import java.awt.EventQueue
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

object notifySend {
    private interface Ole32 : StdCallLibrary {
        fun CoInitializeEx(reserved: Pointer?, coInit: Int): Int
        fun CoUninitialize()
    }

    private val ole32: Ole32 by lazy {
        Native.load("ole32", Ole32::class.java)
    }

    private var initialized = false
    private var schedulerStarted = false

    @Volatile
    private var nativePostError: String? = null

    private val scheduler = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread({
            val comResult = ole32.CoInitializeEx(null, 0)
            try {
                runnable.run()
            } finally {
                if (comResult >= 0) {
                    ole32.CoUninitialize()
                }
            }
        }, "Splanner-NotificationScheduler").apply {
            isDaemon = true
        }
    }

    fun startScheduler() {
        initialize()
        if (!initialized || schedulerStarted) return

        schedulerStarted = true
        scheduler.scheduleWithFixedDelay(
            {
                try {
                    post_all()
                } catch (e: Exception) {
                    System.err.println("Splanner notification check failed: ${e.message}")
                    e.printStackTrace()
                }
            },
            1,
            1,
            TimeUnit.MINUTES
        )
    }

    fun shutdown() {
        if (schedulerStarted) {
            scheduler.shutdownNow()
            schedulerStarted = false
        }
    }

    fun initialize() {
        if (initialized) return

        NotificationManager.init("Splanner", "com.windows.splanner")
        NotificationManager.listener = object : NotificationClickListener {
            override fun onNotificationClicked(identifier: Int) {
                dispatchNotificationAction(identifier, null)
            }

            override fun onNotificationActionClicked(identifier: Int, index: Int) {
                dispatchNotificationAction(identifier, index)
            }
        }
        NotificationManager.logHandler = { message ->
            if (
                message.contains("Could not launch your toast notification", ignoreCase = true) ||
                message.contains("system is not compatible", ignoreCase = true)
            ) {
                nativePostError = message
            }
        }
        initialized = true
    }

    private fun dispatchNotificationAction(identifier: Int, actionIndex: Int?) {
        EventQueue.invokeLater {
            val notification = NotificationStorage.find(identifier.toLong())
                ?: return@invokeLater

            val taskId = notification.taskId
            when {
                actionIndex == null -> openNotificationTarget(notification)
                taskId == null -> {
                    if (actionIndex == 0) openNotificationTarget(notification)
                    // Индекс 1 — «Закрыть»: системное уведомление закрывается,
                    // а запись помечается прочитанной ниже.
                }
                else -> when (actionIndex) {
                    0 -> openNotificationTarget(notification)
                    1 -> completeTask(notification.goalId, taskId)
                    2 -> postponeTask(notification.goalId, taskId)
                    // Индекс 3 — «Закрыть».
                }
            }

            NotificationStorage.markRead(notification.id)
        }
    }

    private fun openNotificationTarget(notification: AppNotification) {
        val goalId = notification.goalId ?: return
        val taskId = notification.taskId

        val openHandler = notificationOpenHandler
        if (openHandler != null) {
            openHandler(goalId, taskId)
        } else if (taskId != null) {
            openTaskFromNotification(goalId, taskId)
        } else {
            openGoalFromNotification(goalId)
        }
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
        val autoCompleteEnabled = SettingsProvider.getProperty("auto_complete") != 0
        val newState = when {
            goal.state == GoalState.CANCELLED -> GoalState.CANCELLED
            allDone && autoCompleteEnabled -> GoalState.COMPLETED
            goal.state == GoalState.PAUSED -> GoalState.PAUSED
            updatedTasks.any { it.completed } && goal.state == GoalState.NOT_STARTED ->
                GoalState.IN_PROGRESS
            else -> goal.state
        }

        saveGoal(
            goal.copy(
                tasks = updatedTasks,
                state = newState
            ),
            1
        )
        goalsRefreshKey++

        if (allDone && newState == GoalState.COMPLETED) {
            showMessage("Цель достигнута. Отличная работа!")
        } else {
            showMessage("Задача отмечена выполненной")
        }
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
            arrayOf(
                "Открыть задачу",
                "Выполнить",
                "Отложить на 1 день",
                "Закрыть"
            )
        } else {
            arrayOf("Открыть цель", "Закрыть")
        }

        try {
            // Notification4J сообщает о нативной ошибке через logHandler,
            // а не через результат postNotification().
            nativePostError = null
            NotificationManager.getInstance().postNotification(
                title,
                notifyData,
                notificationId.toInt(),
                actions
            )
            nativePostError?.let { error ->
                throw IllegalStateException(error)
            }

            // Запись считается отправленной только если WinToast не сообщил об ошибке.
            NotificationStorage.markPosted(notificationId)
        } catch (e: Exception) {
            // is_posted остаётся равным 0, поэтому следующий цикл повторит отправку.
            System.err.println("Unable to post Splanner notification: ${e.message}")
            e.printStackTrace()
        }
    }

    fun post_all() {
        val today = LocalDate.now()
        val now = LocalDateTime.now()

        GoalStorage.load().forEach { goal ->
            if (goal.state == GoalState.COMPLETED || goal.state == GoalState.CANCELLED) return@forEach

            goal.deadline?.let { deadline ->
                val deadlineAt = deadline.atTime(goal.deadlineTime ?: LocalTime.of(12, 0))
                val daysUntilDeadline = java.time.temporal.ChronoUnit.DAYS.between(today, deadline)

                val type = when {
                    deadlineAt.isBefore(now) -> "goal_overdue"
                    daysUntilDeadline == 0L -> "goal_deadline"
                    daysUntilDeadline == 1L -> "goal_due_tomorrow"
                    daysUntilDeadline == 2L -> "goal_due_in_2_days"
                    else -> null
                }

                when (type) {
                    "goal_overdue" -> post_notification(
                        goal.id, "Цель просрочена", goal.title,
                        type = type,
                        eventKey = "$type:${goal.id}:$deadlineAt"
                    )
                    "goal_deadline" -> post_notification(
                        goal.id, "Срок цели истекает сегодня", goal.title,
                        type = type,
                        eventKey = "$type:${goal.id}:$deadlineAt"
                    )
                    "goal_due_tomorrow" -> post_notification(
                        goal.id, "Срок цели завтра", goal.title,
                        type = type,
                        // Новый ключ позволяет повторно проверить напоминание,
                        // если прежняя запись уже была помечена как отправленная.
                        eventKey = "$type:${goal.id}:$deadlineAt:v2"
                    )
                    "goal_due_in_2_days" -> post_notification(
                        goal.id, "Срок цели через 2 дня", goal.title,
                        type = type,
                        eventKey = "$type:${goal.id}:$deadlineAt"
                    )
                }
            }

            val taskNotificationDays = (
                SettingsProvider.getProperty("task_notification_days") ?: 1
            ).coerceIn(0, 30)

            goal.tasks.filter { !it.completed && it.deadline != null }.forEach { task ->
                val deadline = task.deadline!!
                val deadlineAt = deadline.atTime(task.deadlineTime ?: LocalTime.of(12, 0))
                val type = when {
                    deadlineAt.isBefore(now) -> "task_overdue"
                    deadline == today.plusDays(taskNotificationDays.toLong()) ->
                        "task_due_in_${taskNotificationDays}_days"
                    else -> null
                } ?: return@forEach

                val title = when (type) {
                    "task_overdue" -> "Задача просрочена"
                    else -> when (taskNotificationDays) {
                        0 -> "Срок задачи сегодня"
                        1 -> "Срок задачи завтра"
                        else -> "Срок задачи через $taskNotificationDays дн."
                    }
                }
                post_notification(
                    id = task.id,
                    title = title,
                    notifyData = "${goal.title}: ${task.title}",
                    type = type,
                    goalId = goal.id,
                    taskId = task.id,
                    eventKey = "$type:${goal.id}:${task.id}:$deadlineAt"
                )
            }
        }
    }
}
