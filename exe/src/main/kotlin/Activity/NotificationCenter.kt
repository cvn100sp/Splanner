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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter

@Composable
fun NotificationCenterButton() {
    var showCenter by remember { mutableStateOf(false) }
    var unread by remember { mutableIntStateOf(NotificationStorage.unreadCount()) }

    IconButton(onClick = {
        unread = NotificationStorage.unreadCount()
        showCenter = true
    }) {
        Box {
            Icon(Icons.Default.Notifications, contentDescription = "Центр уведомлений")
            if (unread > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(17.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (unread > 9) "9+" else unread.toString(),
                        color = MaterialTheme.colorScheme.onError,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }

    if (showCenter) {
        NotificationCenterDialog(
            onDismiss = { showCenter = false },
            onChanged = { unread = NotificationStorage.unreadCount() }
        )
    }
}

@Composable
private fun NotificationCenterDialog(
    onDismiss: () -> Unit,
    onChanged: () -> Unit
) {
    var notifications by remember { mutableStateOf(NotificationStorage.load()) }
    val formatter = remember { DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Центр уведомлений") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (notifications.isEmpty()) {
                    Text(
                        "Уведомлений пока нет",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(notifications, key = { it.id }) { notification ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(
                                        if (notification.isRead)
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        else
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                    )
                                    .clickable {
                                        if (!notification.isRead) {
                                            NotificationStorage.markRead(notification.id)
                                            notifications = NotificationStorage.load()
                                            onChanged()
                                        }
                                    }
                                    .padding(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        notification.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (!notification.isRead) {
                                        Box(
                                            Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                }
                                Text(notification.message, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    notification.createdAt.format(formatter),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(
                    onClick = {
                        NotificationStorage.markAllRead()
                        notifications = NotificationStorage.load()
                        onChanged()
                    },
                    enabled = notifications.any { !it.isRead }
                ) { Text("Прочитать все") }
                TextButton(onClick = onDismiss) { Text("Закрыть") }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    NotificationStorage.clear()
                    notifications = emptyList()
                    onChanged()
                },
                enabled = notifications.isNotEmpty()
            ) { Text("Очистить историю") }
        }
    )
}
