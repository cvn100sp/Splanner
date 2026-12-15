
package com.windows.splanner

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.PendingActions
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import javax.imageio.ImageIO
import kotlin.math.roundToInt

private data class ReportGoal(
    val title: String,
    val completedTasks: Int,
    val totalTasks: Int
) {
    val progress: Float
        get() = if (totalTasks == 0) 0f
        else completedTasks.toFloat() / totalTasks
}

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

    var goals = GoalStorage.load()
    val today = LocalDate.now()

    goals = when (selectedPeriod) {
        "Последние 7 дней" -> goals.filter {
            it.deadline != null &&
                    !it.deadline.isBefore(today.minusDays(6)) &&
                    !it.deadline.isAfter(today)
        }

        "Последние 30 дней" -> goals.filter {
            it.deadline != null &&
                    !it.deadline.isBefore(today.minusDays(29)) &&
                    !it.deadline.isAfter(today)
        }

        "Последние 90 дней" -> goals.filter {
            it.deadline != null &&
                    !it.deadline.isBefore(today.minusDays(89)) &&
                    !it.deadline.isAfter(today)
        }

        else -> goals
    }

    val stats = remember(goals) {
        calculateStatistics(goals)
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

    val archivedGoals = remember {
        GoalArchiveStorage.load()
    }

    val totalGoals = goals.size + archivedGoals.size
    val completedGoals = stats.completedGoals
    val activeGoals = stats.activeGoals
    val archivedGoalsCount = archivedGoals.size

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
    var expanded by remember {
        mutableStateOf(false)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ReportStatCard(
                            title = "Всего целей",
                            value = totalGoals.toString(),
                            icon = Icons.Default.Flag,
                            modifier = Modifier.weight(1f)
                        )

                        ReportStatCard(
                            title = "Завершено",
                            value = completedGoals.toString(),
                            icon = Icons.Default.CheckCircle,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ReportStatCard(
                            title = "Активные",
                            value = activeGoals.toString(),
                            icon = Icons.Default.PendingActions,
                            modifier = Modifier.weight(1f)
                        )

                        ReportStatCard(
                            title = "В архиве",
                            value = archivedGoalsCount.toString(),
                            icon = Icons.Default.TaskAlt,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    ReportCard(title = "Общий прогресс") {
                        val animatedProgress by animateFloatAsState(
                            targetValue = overallProgress,
                            animationSpec = tween(900),
                            label = "overallProgress"
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(112.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    progress = { animatedProgress },
                                    modifier = Modifier.fillMaxSize(),
                                    strokeWidth = 10.dp,
                                    strokeCap = StrokeCap.Round
                                )

                                Text(
                                    "${(overallProgress * 100).toInt()}%",
                                    fontSize = 23.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(Modifier.width(20.dp))

                            Column {
                                Text(
                                    "Выполнение задач",
                                    fontWeight = FontWeight.SemiBold
                                )

                                Spacer(Modifier.height(6.dp))

                                Text(
                                    "$completedTasks из $totalTasks задач выполнено",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }

                item {
                    ReportCard(title = "Распределение целей") {
                        val statuses = listOf(
                            Triple("Завершено", stats.completedGoals, Color(0xFF4CAF50)),
                            Triple("Активные", stats.activeGoals, Color(0xFF2196F3)),
                            Triple("Приостановлены", stats.pausedGoals, Color(0xFFFF9800)),
                            Triple("Отменены", stats.cancelledGoals, Color(0xFF9E9E9E))
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPieChart(
                                values = statuses.map {
                                    it.second.toFloat()
                                },
                                colors = statuses.map {
                                    it.third
                                },
                                modifier = Modifier.size(120.dp)
                            )

                            Spacer(Modifier.width(20.dp))

                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                statuses.forEach { (name, value, color) ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(color)
                                        )

                                        Spacer(Modifier.width(8.dp))

                                        Text(
                                            "$name: $value",
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        horizontalArrangement = Arrangement.Start,
                        modifier=Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Прогресс по целям",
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
                            }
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
                                .thenByDescending { it.deadline }
                        )

                    GoalSort.PROGRESS ->
                        goals.sortedByDescending {
                            it.progress
                        }
                }
                if (sortMode != GoalSort.DEFAULT && isAscending) {
                    sortedGoals = sortedGoals.reversed()
                }

                items(sortedGoals) { goal ->
                    GoalReportItem(
                        ReportGoal(
                            title = goal.title,
                            completedTasks = goal.tasks.count {
                                it.completed
                            },
                            totalTasks = goal.tasks.size
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportStatCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(12.dp))

            Text(
                value,
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                title,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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
private fun StatusPieChart(
    values: List<Float>,
    colors: List<Color>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val total = values.sum()

        if (total <= 0f) return@Canvas

        var startAngle = -90f

        values.forEachIndexed { index, value ->
            val sweepAngle = value / total * 360f

            drawArc(
                color = colors[index],
                startAngle = startAngle,
                sweepAngle = sweepAngle,
                useCenter = false,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 22.dp.toPx(),
                    cap = StrokeCap.Butt
                )
            )

            startAngle += sweepAngle
        }
    }
}

@Composable
private fun GoalReportItem(goal: ReportGoal) {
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
                    goal.title,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )

                Text(
                    "${(goal.progress * 100).roundToInt()}%",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(12.dp))

            LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape),
                strokeCap = StrokeCap.Round
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "${goal.completedTasks} из ${goal.totalTasks} задач",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
