package com.windows.splanner

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun NotificationCenterButton() {
    var showCenter by remember { mutableStateOf(false) }
    var unread by remember { mutableIntStateOf(NotificationStorage.unreadCount()) }
    var refresh by remember { mutableIntStateOf(0) }

    IconButton(
        onClick = {
            unread = NotificationStorage.unreadCount()
            refresh++
            showCenter = true
        },
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)),
        colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    ) {
        Box {
            Icon(
                Icons.Default.Notifications,
                contentDescription = "Уведомления",
                tint = MaterialTheme.colorScheme.onSurface
            )
            if (unread > 0) {
                Box(
                    modifier = Modifier.align(Alignment.TopEnd).size(17.dp)
                        .clip(CircleShape).background(MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (unread > 9) "9+" else unread.toString(),
                        color = MaterialTheme.colorScheme.onError,
                        style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    if (showCenter) {
        NotificationCenterDialog(
            onDismiss = { showCenter = false },
            onChanged = { unread = NotificationStorage.unreadCount(); refresh++ }
        )
    }
}

@Composable
private fun NotificationCenterDialog(onDismiss: () -> Unit, onChanged: () -> Unit) {
    var notifications by remember { mutableStateOf(NotificationStorage.load()) }
    var selected by remember { mutableStateOf<AppNotification?>(null) }
    var rescheduleTarget by remember { mutableStateOf<AppNotification?>(null) }
    val formatter = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm") }

    fun reload() {
        notifications = NotificationStorage.load()
        onChanged()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Центр уведомлений") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (notifications.isEmpty()) {
                    Text("Уведомлений пока нет", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 430.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(notifications, key = { it.id }) { item ->
                            Column(
                                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium)
                                    .background(if (item.isRead)
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .35f)
                                    else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = .55f))
                                    .clickable {
                                        if (!item.isRead) NotificationStorage.markRead(item.id)
                                        selected = item
                                        reload()
                                    }.padding(12.dp)
                            ) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                Text(item.message, style = MaterialTheme.typography.bodyMedium)
                                Text(item.createdAt.format(formatter),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { NotificationStorage.markAllRead(); reload() },
                    enabled = notifications.any { !it.isRead }) { Text("Прочитать все") }
                TextButton(onClick = onDismiss) { Text("Закрыть") }
            }
        },
        dismissButton = {
            TextButton(onClick = { NotificationStorage.clear(); reload() },
                enabled = notifications.isNotEmpty()) { Text("Очистить историю") }
        }
    )

    selected?.let { item ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(item.title) },
            text = { Text(item.message) },
            confirmButton = {
                Row {
                    if (item.goalId != null) {
                        TextButton(onClick = {
                            selected = null
                            onDismiss()
                            openGoalFromNotification(item.goalId)
                        }) { Text("Открыть цель") }
                    }
                    TextButton(onClick = {
                        val goalId = item.goalId
                        val taskId = item.taskId
                        if (goalId != null && taskId != null) {
                            val goal = GoalStorage.load().firstOrNull { it.id == goalId }
                            val task = goal?.tasks?.firstOrNull { it.id == taskId }
                            if (goal != null && task != null && !task.completed) {
                                val index = goal.tasks.indexOf(task)
                                if (index == 0 || goal.tasks[index - 1].completed) {
                                    val tasks = goal.tasks.map {
                                        if (it.id == taskId) it.copy(completed = true) else it
                                    }
                                    val allDone = tasks.isNotEmpty() && tasks.all { it.completed }
                                    val updated = goal.copy(tasks = tasks,
                                        state = if (allDone) GoalState.COMPLETED else GoalState.IN_PROGRESS)
                                    saveGoal(updated, 1)
                                    goalsRefreshKey++
                                    showMessage("Задача отмечена выполненной")
                                } else {
                                    showMessage("Сначала выполните предыдущую задачу")
                                }
                            }
                        }
                        selected = null
                        onChanged()
                    }, enabled = item.taskId != null) { Text("Выполнить") }
                }
            },
            dismissButton = {
                Row {
                    if (item.taskId != null && item.goalId != null) {
                        TextButton(onClick = { rescheduleTarget = item; selected = null }) {
                            Text("Перенести на завтра")
                        }
                    }
                    TextButton(onClick = {
                        NotificationStorage.delete(item.id)
                        selected = null
                        reload()
                    }) { Text("Удалить") }
                }
            }
        )
    }

    rescheduleTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { rescheduleTarget = null },
            title = { Text("Перенести срок") },
            text = { Text("Установить срок задачи на завтра?") },
            confirmButton = {
                TextButton(onClick = {
                    val goal = item.goalId?.let { id -> GoalStorage.load().firstOrNull { it.id == id } }
                    val task = goal?.tasks?.firstOrNull { it.id == item.taskId }
                    if (goal != null && task != null) {
                        val tomorrow = LocalDate.now().plusDays(1)
                        val index = goal.tasks.indexOf(task)
                        val previous = goal.tasks.getOrNull(index - 1)
                        val next = goal.tasks.getOrNull(index + 1)
                        val previousDate = previous?.deadline
                        val nextDate = next?.deadline
                        if ((previousDate == null || !tomorrow.isBefore(previousDate)) &&
                            (nextDate == null || !tomorrow.isAfter(nextDate))) {
                            val updated = goal.copy(tasks = goal.tasks.map {
                                if (it.id == task.id) it.copy(deadline = tomorrow) else it
                            })
                            saveGoal(updated, 1)
                            goalsRefreshKey++
                            showMessage("Срок задачи перенесён на завтра")
                        } else {
                            showMessage("Нельзя нарушать последовательность сроков задач")
                        }
                    }
                    NotificationStorage.delete(item.id)
                    rescheduleTarget = null
                    reload()
                }) { Text("Перенести") }
            },
            dismissButton = {
                TextButton(onClick = { rescheduleTarget = null }) { Text("Отмена") }
            }
        )
    }
}
