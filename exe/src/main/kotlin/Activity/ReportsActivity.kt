
package com.windows.splanner

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import javax.imageio.ImageIO
import kotlin.math.roundToInt

private val reportDateFormatter =
    DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru", "RU"))

private val reportTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm")

fun loadWallpaper(path: String): ImageBitmap {
    val stream = object {}.javaClass.getResourceAsStream(path)
        ?: throw IllegalStateException("Изображение $path не найдено в resources")

    val bufferedImage = stream.use {
        ImageIO.read(it)
    } ?: throw IllegalStateException("Не удалось загрузить изображение $path")

    return bufferedImage.toComposeImageBitmap()
}

@Composable
fun ReportsScreen(
    onBack: () -> Unit
) {
    var selectedPeriod by remember {
        mutableStateOf("Всё время")
    }

    var periodMenuExpanded by remember {
        mutableStateOf(false)
    }

    var selectedGoalId by remember {
        mutableStateOf<Int?>(null)
    }

    var goalMenuExpanded by remember {
        mutableStateOf(false)
    }

    val activeGoals = remember(goalsRefreshKey) {
        GoalStorage.load().filter {
            it.state == GoalState.IN_PROGRESS
        }
    }
    val today = LocalDate.now()

    val periodGoals = when (selectedPeriod) {
        "Последние 7 дней" -> activeGoals.filter {
            it.deadline != null &&
                    !it.deadline.isBefore(today.minusDays(6)) &&
                    !it.deadline.isAfter(today)
        }

        "Последние 30 дней" -> activeGoals.filter {
            it.deadline != null &&
                    !it.deadline.isBefore(today.minusDays(29)) &&
                    !it.deadline.isAfter(today)
        }

        "Последние 90 дней" -> activeGoals.filter {
            it.deadline != null &&
                    !it.deadline.isBefore(today.minusDays(89)) &&
                    !it.deadline.isAfter(today)
        }

        else -> activeGoals
    }

    val goals = periodGoals.filter {
        selectedGoalId == null || it.id == selectedGoalId
    }

    val totalTasks = goals.sumOf {
        it.tasks.size
    }

    val completedTasks = goals.sumOf { goal ->
        goal.tasks.count { it.completed }
    }

    val overallProgress =
        if (totalTasks == 0) 0f
        else completedTasks.toFloat() / totalTasks

    val wallpaper = remember {
        SettingsProvider.getProperty("wallpaper")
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
    var isAscending by remember {
        mutableStateOf(false)
    }
    var sortMode by remember {
        mutableStateOf(GoalSort.DEFAULT)
    }

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Image(
            bitmap = wallpaperBitmap,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Default.ArrowBackIosNew,
                        contentDescription = "Назад"
                    )
                }

                Text(
                    text = "Отчёты",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )

                Icon(
                    Icons.Default.Assessment,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            HorizontalDivider()

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Box {
                        OutlinedButton(
                            onClick = {
                                periodMenuExpanded = true
                            }
                        ) {
                            Text(selectedPeriod)
                        }

                        DropdownMenu(
                            expanded = periodMenuExpanded,
                            onDismissRequest = {
                                periodMenuExpanded = false
                            }
                        ) {
                            listOf(
                                "Последние 7 дней",
                                "Последние 30 дней",
                                "Последние 90 дней",
                                "Всё время"
                            ).forEach { period ->
                                DropdownMenuItem(
                                    text = {
                                        Text(period)
                                    },
                                    onClick = {
                                        selectedPeriod = period
                                        periodMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    Box {
                        OutlinedButton(
                            onClick = {
                                goalMenuExpanded = true
                            }
                        ) {
                            Text(
                                activeGoals.firstOrNull {
                                    it.id == selectedGoalId
                                }?.title ?: "Все активные цели"
                            )
                        }

                        DropdownMenu(
                            expanded = goalMenuExpanded,
                            onDismissRequest = {
                                goalMenuExpanded = false
                            }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Все активные цели") },
                                onClick = {
                                    selectedGoalId = null
                                    goalMenuExpanded = false
                                }
                            )

                            activeGoals.forEach { goal ->
                                DropdownMenuItem(
                                    text = { Text(goal.title) },
                                    onClick = {
                                        selectedGoalId = goal.id
                                        goalMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                item {
                    ReportCard(title = "Общий прогресс активных целей") {
                        val animatedProgress by animateFloatAsState(
                            targetValue = overallProgress,
                            animationSpec = tween(900),
                            label = "overallProgress"
                        )

                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),
                            strokeCap = StrokeCap.Round
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            "${(overallProgress * 100).roundToInt()}% — " +
                                    "$completedTasks из $totalTasks задач выполнено",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Динамика достижения целей",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.weight(1f))

                        SortDropdownMenu(
                            selectedSort = sortMode,
                            isAscending = isAscending,
                            onSortSelected = { sort, ascending ->
                                sortMode = sort
                                isAscending = ascending
                            },
                            isEmpty = goals.isEmpty()
                        )
                    }
                }

                var sortedGoals = when (sortMode) {
                    GoalSort.DEFAULT -> goals

                    GoalSort.TITLE ->
                        goals.sortedBy {
                            it.title.lowercase()
                        }

                    GoalSort.DEADLINE_ASC ->
                        goals.sortedWith(
                            compareBy<Goal> { it.deadline == null }
                                .thenBy { it.deadline }
                        )

                    GoalSort.DEADLINE_DESC ->
                        goals.sortedWith(
                            compareBy<Goal> { it.deadline == null }
                                .thenBy { it.deadline }
                        )

                    GoalSort.PROGRESS ->
                        goals.sortedBy {
                            it.progress
                        }
                }
                if (sortMode != GoalSort.DEFAULT && !isAscending) {
                    sortedGoals = sortedGoals.reversed()
                }

                items(sortedGoals) { goal ->
                    GoalReportItem(goal)
                }
            }
        }
    }
}

@Composable
private fun ReportCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp)
        ) {
            Text(
                title,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(18.dp))

            content()
        }
    }
}

@Composable
private fun GoalReportItem(goal: Goal) {
    val completedTasks = goal.tasks.count { it.completed }
    val currentTaskIndex = goal.tasks.indexOfFirst { !it.completed }
    val animatedProgress by animateFloatAsState(
        targetValue = goal.progress,
        animationSpec = tween(800),
        label = "goalReportProgress"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = goal.title,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    "${(goal.progress * 100).roundToInt()}%",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            goal.deadline?.let { deadline ->
                Text(
                    "Срок цели: ${deadline.format(reportDateFormatter)}" +
                            (goal.deadlineTime?.let {
                                " ${it.format(reportTimeFormatter)}"
                            } ?: ""),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50)),
                strokeCap = StrokeCap.Round
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "$completedTasks из ${goal.tasks.size} задач выполнено",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp)
            )

            if (goal.tasks.isEmpty()) {
                Text(
                    "Для цели пока не добавлены этапы",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    goal.tasks.forEachIndexed { index, task ->
                        val isCurrent = index == currentTaskIndex
                        val taskColor = if (task.completed) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                "${index + 1}. ${task.title}",
                                fontWeight = if (isCurrent) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                },
                                textDecoration = if (task.completed) {
                                    TextDecoration.LineThrough
                                } else {
                                    TextDecoration.None
                                },
                                color = taskColor
                            )

                            if (task.description.isNotBlank()) {
                                Text(
                                    task.description,
                                    fontSize = 12.sp,
                                    color = taskColor
                                )
                            }

                            val taskDeadline = task.deadline?.format(
                                reportDateFormatter
                            )?.let { date ->
                                date + (task.deadlineTime?.let {
                                    " ${it.format(reportTimeFormatter)}"
                                } ?: "")
                            } ?: "Не задан"

                            Text(
                                "Срок: $taskDeadline",
                                fontSize = 12.sp,
                                color = taskColor
                            )
                        }
                    }
                }
            }
        }
    }
}
