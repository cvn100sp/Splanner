 
package com.windows.splanner

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsScreen(onBack: () -> Unit) {

    var wallpaper by remember {
        mutableIntStateOf(
            SettingsProvider.getProperty("wallpaper") ?: 1
        )
    }
    var appTheme by remember { mutableIntStateOf(SettingsProvider.appTheme) }

    var notifications by remember {
        mutableStateOf(
            SettingsProvider.getProperty("notifications") != 0
        )
    }

    var taskNotificationDays by remember {
        mutableIntStateOf(
            (SettingsProvider.getProperty("task_notification_days") ?: 1).coerceIn(0, 30)
        )
    }

    var confirmDelete by remember {
        mutableStateOf(
            SettingsProvider.getProperty("confirm_delete") != 0
        )
    }

    var autoComplete by remember {
        mutableStateOf(
            SettingsProvider.getProperty("auto_complete") != 0
        )
    }

    var showCompleted by remember {
        mutableStateOf(
            SettingsProvider.getProperty("show_completed") != 0
        )
    }

    var cyanINT by remember {
        mutableIntStateOf(
            SettingsProvider.getProperty("cyan_int") ?: 3
        )
    }

    var showWallpaperDialog by remember {
        mutableStateOf(false)
    }
    var showThemeDialog by remember { mutableStateOf(false) }

    val wallpaperPath = when (wallpaper) {
        2 -> "/drawable/theme_2.jpeg"
        3 -> "/drawable/theme_3.jpeg"
        4 -> "/drawable/theme_4.jpeg"
        else -> "/drawable/theme_1.jpeg"
    }
    val wallpaperBitmap = remember(wallpaper) {
        loadWallpaper(wallpaperPath)
    }
    val wallpaperTextColor = UX.rememberWallpaperContentColor(wallpaperBitmap)

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            bitmap = wallpaperBitmap,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Настройки",
                fontSize = 26.sp,
                color = wallpaperTextColor,
                modifier = Modifier.weight(1f)
            )

            TextButton(
                onClick = onBack,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text("Назад")
            }
        }

        SettingsCard("Внешний вид") {
            SettingsOption(
                title = "Тема приложения",
                description = "Светлая, тёмная или автоматически по настройке Windows",
                value = when (appTheme) {
                    0 -> "Тёмная"
                    1 -> "Светлая"
                    else -> "Как в Windows"
                }
            ) {
                showThemeDialog = true
            }

            SettingsOption(
                title = "Обои",
                description = "Выбор фонового изображения",
                value = "Тема $wallpaper"
            ) {
                showWallpaperDialog = true
            }
        }

        SettingsCard("Уведомления") {
            SettingsSwitch(
                title = "Напоминания",
                description = "Уведомлять об истечении срока цели",
                checked = notifications,
                onCheckedChange = {
                    notifications = it
                    SettingsProvider.setProperty(
                        "notifications",
                        if (it) 1 else 0
                    )
                }
            )

            SettingsInt(
                title = "За какой срок уведомлять о задаче",
                description = "За сколько дней до срока задачи отправлять напоминание",
                value = taskNotificationDays,
                minValue = 0,
                maxValue = 30,
                onValueChange = {
                    taskNotificationDays = it
                    SettingsProvider.setProperty(
                        "task_notification_days",
                        it
                    )
                }
            )
        }

        SettingsCard("Поведение") {
            SettingsSwitch(
                title = "Подтверждать удаление",
                description = "Показывать подтверждение перед удалением",
                checked = confirmDelete,
                onCheckedChange = {
                    confirmDelete = it
                    SettingsProvider.setProperty(
                        "confirm_delete",
                        if (it) 1 else 0
                    )
                }
            )

            SettingsSwitch(
                title = "Автозавершение целей",
                description = "Автоматически завершать цель после выполнения всех задач",
                checked = autoComplete,
                onCheckedChange = {
                    autoComplete = it
                    SettingsProvider.setProperty(
                        "auto_complete",
                        if (it) 1 else 0
                    )
                }
            )
        }

        SettingsCard("Отображение целей") {
            SettingsSwitch(
                title = "Показывать завершённые",
                description = "Отображать завершённые цели в списке",
                checked = showCompleted,
                onCheckedChange = {
                    showCompleted = it
                    SettingsProvider.setProperty(
                        "show_completed",
                        if (it) 1 else 0
                    )
                    WindowsSearchIndex.sync()
                }
            )
        }

        SettingsCard("Подсветка задач") {
            SettingsInt(
                title = "Приближающиеся задачи цели",
                description = "При каком максимальном остатке дней подсвечивать задачу голубым цветом",
                value = cyanINT,
                minValue = 0,
                maxValue = 30,
                onValueChange = {
                    cyanINT = it
                    SettingsProvider.setProperty(
                        "cyan_int",
                        it
                    )
                }
            )
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Готово")
        }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Тема приложения") },
            text = {
                Column {
                    listOf(
                        0 to "Тёмная",
                        1 to "Светлая",
                        2 to "Как в Windows"
                    ).forEach { (value, label) ->
                        TextButton(
                            onClick = {
                                appTheme = value
                                SettingsProvider.setProperty("app_theme", value)
                                showThemeDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (appTheme == value) "✓ $label" else label)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) {
                    Text("Закрыть")
                }
            }
        )
    }

    if (showWallpaperDialog) {
        AlertDialog(
            onDismissRequest = {
                showWallpaperDialog = false
            },
            title = {
                Text("Выбор обоев")
            },
            text = {
                Column {
                    (1..4).forEach { number ->
                        TextButton(
                            onClick = {
                                wallpaper = number
                                SettingsProvider.setProperty(
                                    "wallpaper",
                                    number
                                )
                                showWallpaperDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                if (wallpaper == number) {
                                    "✓ Тема $number"
                                } else {
                                    "Тема $number"
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showWallpaperDialog = false
                    }
                ) {
                    Text("Закрыть")
                }
            }
        )
        }
    }
}

@Composable
private fun SettingsInt(
    title: String,
    description: String,
    value: Int,
    minValue: Int = 0,
    maxValue: Int = 30,
    onValueChange: (Int) -> Unit
) {
    var input by remember(value) {
        mutableStateOf(value.toString())
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title)

        Text(
            text = description,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    onValueChange((value - 1).coerceAtLeast(minValue))
                },
                enabled = value > minValue
            ) {
                Text("−")
            }

            androidx.compose.material3.OutlinedTextField(
                value = input,
                onValueChange = { newValue ->
                    if (newValue.isEmpty() || newValue.all { it.isDigit() }) {
                        input = newValue

                        newValue.toIntOrNull()?.let {
                            if (it in minValue..maxValue) {
                                onValueChange(it)
                            }
                        }
                    }
                },
                modifier = Modifier.width(100.dp),
                singleLine = true,
                label = {
                    Text("Дней")
                }
            )

            OutlinedButton(
                onClick = {
                    onValueChange((value + 1).coerceAtMost(maxValue))
                },
                enabled = value < maxValue
            ) {
                Text("+")
            }
        }

        Text(
            text = "Допустимый диапазон: $minValue–$maxValue",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = title,
                fontSize = 19.sp,
                color = MaterialTheme.colorScheme.primary
            )

            content()
        }
    }
}

@Composable
private fun SettingsSwitch(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(title)

            Text(
                text = description,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SettingsOption(
    title: String,
    description: String,
    value: String,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(title)

            Text(
                text = description,
                fontSize = 12.sp
            )

            Text(
                text = value,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
