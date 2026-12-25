package com.windows.splanner

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val calendarDateFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru", "RU"))
private val calendarShortDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale("ru", "RU"))
private val calendarTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun CalendarActivity(
    onBack: () -> Unit,
    onOpenGoal: (Int) -> Unit
) {
    val goals = remember(goalsRefreshKey) { GoalStorage.load() }
    var displayedMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }

    val wallpaper = SettingsProvider.wallpaperTheme
    val wallpaperButtonStyle = UX.wallpaperButtonStyle(wallpaper)
    val wallpaperTextColor = when (wallpaper) {
        1 -> Color(0xFFF7F4FF)
        2 -> Color(0xFF59300F)
        3 -> Color(0xFF38234F)
        4 -> Color(0xFF29256E)
        else -> Color(0xFF29256E)
    }
    val wallpaperPath = when (wallpaper) {
        2 -> "/drawable/theme_2.jpeg"
        3 -> "/drawable/theme_3.jpeg"
        4 -> "/drawable/theme_4.jpeg"
        else -> "/drawable/theme_1.jpeg"
    }
    val wallpaperBitmap = remember(wallpaper) {
        loadWallpaper(wallpaperPath)
    }

    // Дата отмечается в календаре, если на неё назначен срок цели или хотя бы одной задачи.
    val eventDates = remember(goals) {
        buildSet {
            goals.forEach { goal ->
                goal.deadline?.let(::add)
                goal.tasks.forEach { task -> task.deadline?.let(::add) }
            }
        }
    }

    // На выбранный день выводится целая цель, если на него приходится её дедлайн
    // либо дедлайн любого из этапов. В карточке остаются видны все этапы цели.
    val selectedGoals = remember(goals, selectedDate) {
        goals.filter { goal ->
            goal.deadline == selectedDate ||
                goal.tasks.any { task -> task.deadline == selectedDate }
        }.sortedWith(
            compareBy<Goal> { it.deadline == null }
                .thenBy { it.deadline }
                .thenBy { it.deadlineTime }
                .thenBy { it.title.lowercase(Locale("ru")) }
        )
    }

    val monthDays = remember(displayedMonth) {
        val first = displayedMonth.atDay(1)
        val offset = first.dayOfWeek.value - 1
        val count = ((offset + displayedMonth.lengthOfMonth() + 6) / 7) * 7
        (0 until count).map { first.minusDays(offset.toLong()).plusDays(it.toLong()) }
    }
    val monthFormatter = remember {
        DateTimeFormatter.ofPattern("LLLL yyyy", Locale("ru", "RU"))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            bitmap = wallpaperBitmap,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(40.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.background(
                    wallpaperButtonStyle.containerColor,
                    RoundedCornerShape(50)
                ),
                colors = IconButtonDefaults.iconButtonColors(
                    contentColor = wallpaperButtonStyle.contentColor
                )
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Назад")
            }
            Text(
                "Календарь",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = wallpaperTextColor
            )
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = {
                    selectedDate = LocalDate.now()
                    displayedMonth = YearMonth.now()
                },
                modifier = Modifier.background(
                    wallpaperButtonStyle.containerColor,
                    RoundedCornerShape(50)
                ),
                colors = ButtonDefaults.textButtonColors(
                    contentColor = wallpaperButtonStyle.contentColor
                )
            ) { Text("Сегодня") }
        }

        Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Левая колонка — компактный календарь месяца.
            Column(
                modifier = Modifier.width(360.dp).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    IconButton(
                        onClick = { displayedMonth = displayedMonth.minusMonths(1) },
                        modifier = Modifier.background(
                            wallpaperButtonStyle.containerColor,
                            RoundedCornerShape(50)
                        ),
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = wallpaperButtonStyle.contentColor
                        )
                    ) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Предыдущий месяц")
                    }
                    Text(
                        displayedMonth.format(monthFormatter).replaceFirstChar { it.titlecase(Locale("ru")) },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = wallpaperTextColor,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    IconButton(
                        onClick = { displayedMonth = displayedMonth.plusMonths(1) },
                        modifier = Modifier.background(
                            wallpaperButtonStyle.containerColor,
                            RoundedCornerShape(50)
                        ),
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = wallpaperButtonStyle.contentColor
                        )
                    ) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Следующий месяц")
                    }
                }

                Row(Modifier.fillMaxWidth()) {
                    listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс").forEach { day ->
                        Box(Modifier.weight(1f).height(28.dp), contentAlignment = Alignment.Center) {
                            Text(
                                day,
                                style = MaterialTheme.typography.labelSmall,
                                color = wallpaperTextColor.copy(alpha = 0.78f)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    monthDays.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            week.forEach { date ->
                                val isSelected = date == selectedDate
                                val isToday = date == LocalDate.now()
                                val hasEntries = date in eventDates
                                Box(
                                    modifier = Modifier.weight(1f).aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                        )
                                        .clickable {
                                            selectedDate = date
                                            displayedMonth = YearMonth.from(date)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            date.dayOfMonth.toString(),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                date.month != displayedMonth.month ->
                                                    wallpaperTextColor.copy(alpha = 0.35f)
                                                else -> wallpaperTextColor
                                            },
                                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                                        )
                                        if (hasEntries) {
                                            Box(
                                                Modifier.padding(top = 2.dp).size(5.dp).clip(CircleShape)
                                                    .background(
                                                        if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                        else MaterialTheme.colorScheme.primary
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.weight(1f))
                Text(
                    "Точка отмечает дни с дедлайнами",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.labelSmall,
                    color = wallpaperTextColor.copy(alpha = 0.78f),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }

            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Правая колонка — содержимое выбранного дня.
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            selectedDate.format(calendarDateFormatter),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = wallpaperTextColor
                        )
                        Text(
                            "${selectedGoals.size} целей с дедлайнами",
                            style = MaterialTheme.typography.labelMedium,
                            color = wallpaperTextColor.copy(alpha = 0.78f)
                        )
                    }
                }

                if (selectedGoals.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "На эту дату целей и задач нет",
                            color = wallpaperTextColor
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        items(selectedGoals, key = { it.id }) { goal ->
                            CalendarGoalCard(
                                goal = goal,
                                selectedDate = selectedDate,
                                onClick = { onOpenGoal(goal.id) }
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun CalendarGoalCard(
    goal: Goal,
    selectedDate: LocalDate,
    onClick: () -> Unit
) {
    val completedTasks = goal.tasks.count { it.completed }
    val currentTaskIndex = goal.tasks.indexOfFirst { !it.completed }
    val progress = goal.progress.coerceIn(0f, 1f)

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    goal.title,
                    modifier = Modifier.weight(1f),
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    "${(progress * 100).roundToInt()}%",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (goal.description.isNotBlank()) {
                Text(
                    goal.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            goal.deadline?.let { deadline ->
                Text(
                    "Срок цели: ${deadline.format(calendarShortDateFormatter)}" +
                        (goal.deadlineTime?.let { " ${it.format(calendarTimeFormatter)}" } ?: ""),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
            )

            Text(
                "$completedTasks из ${goal.tasks.size} задач выполнено",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (goal.tasks.isEmpty()) {
                Text(
                    "Для цели пока не добавлены задачи",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                goal.tasks.forEachIndexed { index, task ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "${index + 1}. ${task.title}",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (index == currentTaskIndex) FontWeight.Bold else FontWeight.Normal,
                                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSurface
                            )
                            if (task.completed) {
                                Text(
                                    "Выполнено",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            } else if (task.deadline == selectedDate) {
                                Text(
                                    "Срок сегодня",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (task.description.isNotBlank()) {
                            Text(
                                task.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val taskDeadline = task.deadline?.let { date ->
                            date.format(calendarShortDateFormatter) +
                                (task.deadlineTime?.let { " ${it.format(calendarTimeFormatter)}" } ?: "")
                        } ?: "Не задан"
                        Text(
                            "Срок: $taskDeadline",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Text(
                "Нажмите, чтобы открыть цель",
                modifier = Modifier.align(Alignment.End),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
