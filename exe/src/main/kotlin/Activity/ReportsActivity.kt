package com.windows.splanner

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Button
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.imageio.ImageIO
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val reportDateFormatter =
    DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru", "RU"))

private val reportTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm")

private val reportNotStartedColor = Color(0xFF78909C)
private val reportInProgressColor = Color(0xFF4285F4)
private val reportPausedColor = Color(0xFFFFA726)
private val reportCompletedColor = Color(0xFF43A047)
private val reportCancelledColor = Color(0xFFE57373)
private val reportRemainingColor = Color(0xFF9E9E9E)
private val reportOverdueColor = Color(0xFFE53935)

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
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()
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

    val allGoals = remember(goalsRefreshKey) {
        GoalStorage.load()
    }
    var exportDialogIsShown by remember {
        mutableStateOf(false)
    }

    // Обычные цели загружаются целиком, включая цели, размещённые в папках
    // (folderId не должен влиять на включение цели в отчёт).
    // Список активных целей используется для прогресса и карточек отчёта,
    // а аналитика статусов должна учитывать все состояния.
    val activeGoals = remember(allGoals) {
        allGoals.filter { it.state == GoalState.IN_PROGRESS }
    }

    val today = LocalDate.now()

    fun isDateInSelectedPeriod(date: LocalDate?): Boolean {
        if (date == null) return false

        return when (selectedPeriod) {
            "Последние 7 дней" ->
                !date.isBefore(today.minusDays(6)) && !date.isAfter(today)

            "Последние 30 дней" ->
                !date.isBefore(today.minusDays(29)) && !date.isAfter(today)

            "Последние 90 дней" ->
                !date.isBefore(today.minusDays(89)) && !date.isAfter(today)

            else -> true
        }
    }

    // Цель попадает в период, если в него входит срок самой цели
    // или срок хотя бы одного из её этапов.
    fun matchesSelectedPeriod(goal: Goal): Boolean =
        selectedPeriod == "Всё время" ||
                isDateInSelectedPeriod(goal.deadline) ||
                goal.tasks.any { isDateInSelectedPeriod(it.deadline) }

    val periodGoals = allGoals.filter(::matchesSelectedPeriod)
    val selectedPeriodGoals = periodGoals.filter {
        selectedGoalId == null || it.id == selectedGoalId
    }

    // Основной список и экспорт остаются ограничены активными целями.
    val goals = selectedPeriodGoals.filter {
        it.state == GoalState.IN_PROGRESS
    }

    // Аналитика распределения статусов использует все цели выбранного периода.
    val analyticsGoals = selectedPeriodGoals

    if (exportDialogIsShown) {
        ExportDialog(
            onDismiss = { exportDialogIsShown = false },
            onExport = { format ->
                exportReport(goals, format)
                exportDialogIsShown = false
            }
        )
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

    val wallpaper = SettingsProvider.wallpaperTheme
    val wallpaperButtonStyle = UX.appButtonStyle()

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

    var isAscending by remember {
        mutableStateOf(false)
    }

    var sortMode by remember {
        mutableStateOf(GoalSort.DEFAULT)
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

    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        Image(
            bitmap = wallpaperBitmap,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        CompositionLocalProvider(LocalContentColor provides wallpaperTextColor) {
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
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.background(
                        wallpaperButtonStyle.containerColor,
                        RoundedCornerShape(50)
                    ),
                    colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(
                        contentColor = wallpaperButtonStyle.contentColor
                    )
                ) {
                    Icon(
                        Icons.Default.ArrowBackIosNew,
                        contentDescription = "Назад"
                    )
                }

                Text(
                    text = "Отчёты",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = wallpaperTextColor,
                    modifier = Modifier.weight(1f)
                )

                UX.transparentButtonWithImage(
                    text="Экспорт",
                    textColor = wallpaperButtonStyle.contentColor,
                    icon = Icons.Default.Download,
                    containerColor = wallpaperButtonStyle.containerColor,
                    onClick = {
                        exportDialogIsShown = true
                    }
                )

                Icon(
                    Icons.Default.Assessment,
                    contentDescription = null,
                    tint = wallpaperTextColor
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Левая половина — существующее содержимое экрана отчётов.
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(
                        start = 4.dp,
                        end = 4.dp,
                        top = 6.dp,
                        bottom = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    placementSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                        ) {
                            OutlinedButton(
                                onClick = {
                                    periodMenuExpanded = true
                                },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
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
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    placementSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                        ) {
                            OutlinedButton(
                                onClick = {
                                    goalMenuExpanded = true
                                },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                )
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    placementSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                        ) {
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
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    placementSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Динамика достижения целей",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = wallpaperTextColor
                            )

                            Spacer(modifier = Modifier.weight(1f))

                            SortDropdownMenu(
                                selectedSort = sortMode,
                                isAscending = isAscending,
                                onSortSelected = { sort, ascending ->
                                    sortMode = sort
                                    isAscending = ascending
                                },
                                isEmpty = goals.isEmpty(),
                                onLockedClick = {
                                    snackbarScope.launch {
                                        snackbarHostState.showSnackbar("Список пуст!")
                                    }
                                }
                            )
                        }
                    }

                    if (sortedGoals.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    placementSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            ) {
                            ReportCard(title = "Нет данных для отчёта") {
                                Text(
                                    if (selectedGoalId != null) {
                                        "Для выбранной активной цели нет сроков в этом периоде."
                                    } else {
                                        "Нет активных целей со сроками в выбранном периоде."
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            }
                        }
                    } else {
                        items(sortedGoals, key = { it.id }) { goal ->
                            val visibleDeadlineTasks = goal.tasks.withIndex().filter {
                                isDateInSelectedPeriod(it.value.deadline)
                            }
                            Column(
                                modifier = Modifier
                                .fillMaxWidth()
                                .animateItem(
                                    placementSpec = spring(
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            ) {
                                GoalReportItem(goal, visibleDeadlineTasks)
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )

                // Аналитика получает все цели выбранного периода,
                // чтобы диаграмма статусов отражала не только активные цели.
                AnalyticsPanel(
                    goals = analyticsGoals,
                    selectedPeriod = selectedPeriod,
                    wallpaperTextColor = wallpaperTextColor,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }
}

private data class ReportSlice(
    val label: String,
    val value: Int,
    val color: Color
)

private data class TaskCompletionRecord(
    val goalTitle: String,
    val taskTitle: String,
    val completedAt: LocalDateTime
)

private data class CompletionBucket(
    val label: String,
    val count: Int
)

private fun buildCompletionBuckets(
    records: List<TaskCompletionRecord>,
    selectedPeriod: String
): List<CompletionBucket> {
    if (records.isEmpty()) return emptyList()

    val today = LocalDate.now()
    val periodStart = when (selectedPeriod) {
        "Последние 7 дней" -> today.minusDays(6)
        "Последние 30 дней" -> today.minusDays(29)
        "Последние 90 дней" -> today.minusDays(89)
        else -> records.minOf { it.completedAt.toLocalDate() }
    }
    val filteredDates = records.map { it.completedAt.toLocalDate() }
        .filter { !it.isBefore(periodStart) && !it.isAfter(today) }
    if (filteredDates.isEmpty()) return emptyList()

    val weekly = selectedPeriod == "Последние 90 дней"
    val monthly = selectedPeriod == "Всё время"
    val formatter = when {
        monthly -> DateTimeFormatter.ofPattern("MMM yy", Locale("ru", "RU"))
        weekly -> DateTimeFormatter.ofPattern("d MMM", Locale("ru", "RU"))
        else -> DateTimeFormatter.ofPattern("d.M")
    }

    val counts = filteredDates.groupingBy { date ->
        when {
            monthly -> date.withDayOfMonth(1)
            weekly -> date.minusDays((date.dayOfWeek.value - 1).toLong())
            else -> date
        }
    }.eachCount()

    val firstBucket = when {
        monthly -> periodStart.withDayOfMonth(1)
        weekly -> periodStart.minusDays((periodStart.dayOfWeek.value - 1).toLong())
        else -> periodStart
    }
    val lastBucket = when {
        monthly -> today.withDayOfMonth(1)
        weekly -> today.minusDays((today.dayOfWeek.value - 1).toLong())
        else -> today
    }
    val result = mutableListOf<CompletionBucket>()
    var cursor = firstBucket
    while (!cursor.isAfter(lastBucket)) {
        result += CompletionBucket(formatter.format(cursor), counts[cursor] ?: 0)
        cursor = when {
            monthly -> cursor.plusMonths(1)
            weekly -> cursor.plusWeeks(1)
            else -> cursor.plusDays(1)
        }
    }
    return result
}

@Composable
private fun CompletionBarChart(
    records: List<TaskCompletionRecord>,
    selectedPeriod: String
) {
    val buckets = buildCompletionBuckets(records, selectedPeriod)
    val maxCount = buckets.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1

    ReportCard(title = "Сколько задач выполнено по времени") {
        if (buckets.isEmpty()) {
            Text(
                "Нет завершённых задач за выбранный период",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        } else {
            Text(
                when (selectedPeriod) {
                    "Последние 90 дней" -> "Количество за неделю"
                    "Всё время" -> "Количество за месяц"
                    else -> "Количество за день"
                },
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .height(142.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                buckets.forEach { bucket ->
                    Column(
                        modifier = Modifier.width(30.dp).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            bucket.count.toString(),
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(18.dp)
                                .height((88f * bucket.count / maxCount).coerceAtLeast(if (bucket.count > 0) 4f else 0f).dp)
                                .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                .background(reportCompletedColor)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            bucket.label,
                            fontSize = 8.sp,
                            maxLines = 1,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsPanel(
    goals: List<Goal>,
    selectedPeriod: String,
    wallpaperTextColor: Color,
    modifier: Modifier = Modifier
) {
    val statistics = calculateStatistics(goals)
    val periodStart = when (selectedPeriod) {
        "Последние 7 дней" -> LocalDate.now().minusDays(6)
        "Последние 30 дней" -> LocalDate.now().minusDays(29)
        "Последние 90 дней" -> LocalDate.now().minusDays(89)
        else -> null
    }
    val completionHistory = goals.flatMap { goal ->
        goal.tasks.mapNotNull { task ->
            task.completedAt?.let { completedAt ->
                TaskCompletionRecord(goal.title, task.title, completedAt)
            }
        }
    }.filter { record ->
        val completionDate = record.completedAt.toLocalDate()
        !completionDate.isAfter(LocalDate.now()) &&
                (periodStart == null || !completionDate.isBefore(periodStart))
    }.sortedByDescending { it.completedAt }

    val goalStateSlices = listOf(
        ReportSlice(
            "Не начаты",
            goals.count { it.state == GoalState.NOT_STARTED },
            reportNotStartedColor
        ),
        ReportSlice(
            "В процессе",
            goals.count { it.state == GoalState.IN_PROGRESS },
            reportInProgressColor
        ),
        ReportSlice(
            "Приостановлены",
            goals.count { it.state == GoalState.PAUSED },
            reportPausedColor
        ),
        ReportSlice(
            "Завершены",
            goals.count { it.state == GoalState.COMPLETED },
            reportCompletedColor
        ),
        ReportSlice(
            "Отменены",
            goals.count { it.state == GoalState.CANCELLED },
            reportCancelledColor
        )
    )

    val taskSlices = listOf(
        ReportSlice(
            "Выполнено",
            statistics.completedTasks,
            reportCompletedColor
        ),
        ReportSlice(
            "Осталось",
            statistics.pendingTasks,
            reportRemainingColor
        )
    )

    val taskCompletionPercent =
        if (statistics.totalTasks == 0) 0
        else (statistics.completedTasks * 100f / statistics.totalTasks).roundToInt()

    Column(
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Аналитика",
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                color = wallpaperTextColor,
                modifier = Modifier.weight(1f)
            )

            Text(
                "${goals.size} целей",
                fontSize = 12.sp,
                color = wallpaperTextColor
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 4.dp,
                end = 4.dp,
                bottom = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricCard(
                        title = "Всего целей",
                        value = statistics.totalGoals.toString(),
                        modifier = Modifier.weight(1f)
                    )

                    MetricCard(
                        title = "Активные",
                        value = statistics.activeGoals.toString(),
                        accent = reportInProgressColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricCard(
                        title = "Задач выполнено",
                        value = "${statistics.completedTasks} / ${statistics.totalTasks}",
                        accent = reportCompletedColor,
                        modifier = Modifier.weight(1f)
                    )

                    MetricCard(
                        title = "Просрочено задач",
                        value = statistics.overdueTasks.toString(),
                        accent = reportOverdueColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricCard(
                        title = "Завершённые цели",
                        value = statistics.completedGoals.toString(),
                        accent = reportCompletedColor,
                        modifier = Modifier.weight(1f)
                    )

                    MetricCard(
                        title = "Просроченные цели",
                        value = statistics.overdueGoals.toString(),
                        accent = reportOverdueColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                DonutSummaryCard(
                    title = "Выполнение задач",
                    slices = taskSlices,
                    centerValue = "$taskCompletionPercent%",
                    centerLabel = "выполнено",
                    emptyMessage = "Задач пока нет"
                )
            }

            item {
                DonutSummaryCard(
                    title = "Распределение целей по статусам",
                    slices = goalStateSlices,
                    centerValue = statistics.totalGoals.toString(),
                    centerLabel = "всего целей",
                    emptyMessage = "Целей за выбранный период нет"
                )
            }

            item {
                CompletionBarChart(
                    records = completionHistory,
                    selectedPeriod = selectedPeriod
                )
            }

            item {
                ReportCard(title = "История выполнения") {
                    Text(
                        "Выполнено за период: ${completionHistory.size}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    if (completionHistory.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "За выбранный период завершённых задач нет",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    } else {
                        Spacer(Modifier.height(10.dp))
                        val visibleHistory = completionHistory.take(12)
                        visibleHistory.forEachIndexed { index, record ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp)
                            ) {
                                Text(
                                    record.taskTitle,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    record.goalTitle,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${record.completedAt.format(reportDateFormatter)} · ${record.completedAt.format(reportTimeFormatter)}",
                                    fontSize = 11.sp,
                                    color = reportCompletedColor
                                )
                            }
                            if (index != visibleHistory.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                ReportCard(title = "Прогресс по целям") {
                    if (goals.isEmpty()) {
                        Text(
                            "Нет данных для отображения",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        goals.sortedByDescending { it.progress }
                            .take(8)
                            .forEach { goal ->
                                GoalProgressBar(goal)
                            }
                    }
                }
            }

            item {
                Text(
                    "История выполнения учитывает дату и время последней отметки задачи. " +
                            "При снятии отметки дата выполнения очищается.",
                    fontSize = 11.sp,
                    color = wallpaperTextColor,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                value,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                color = accent
            )

            Text(
                title,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DonutSummaryCard(
    title: String,
    slices: List<ReportSlice>,
    centerValue: String,
    centerLabel: String,
    emptyMessage: String
) {
    ReportCard(title = title) {
        if (slices.sumOf { it.value } == 0) {
            Text(
                emptyMessage,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DonutChart(
                    slices = slices,
                    centerValue = centerValue,
                    centerLabel = centerLabel,
                    modifier = Modifier.size(132.dp)
                )

                Spacer(Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    slices.forEach { slice ->
                        LegendItem(slice)
                    }
                }
            }
        }
    }
}

@Composable
private fun DonutChart(
    slices: List<ReportSlice>,
    centerValue: String,
    centerLabel: String,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.value }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val centerColor = MaterialTheme.colorScheme.onSurface
    val captionColor = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier.fillMaxSize()
        ) {
            val strokeWidth = size.minDimension * 0.16f
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset(
                x = (size.width - diameter) / 2f,
                y = (size.height - diameter) / 2f
            )
            val arcSize = Size(diameter, diameter)

            if (total == 0) {
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth)
                )
            } else {
                var startAngle = -90f

                slices.filter { it.value > 0 }.forEach { slice ->
                    val sweepAngle = 360f * slice.value / total

                    drawArc(
                        color = slice.color,
                        startAngle = startAngle,
                        sweepAngle = sweepAngle,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth)
                    )

                    startAngle += sweepAngle
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                centerValue,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = centerColor
            )

            Text(
                centerLabel,
                fontSize = 10.sp,
                color = captionColor
            )
        }
    }
}

@Composable
private fun LegendItem(slice: ReportSlice) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(slice.color)
        )

        Spacer(Modifier.width(7.dp))

        Text(
            slice.label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )

        Text(
            slice.value.toString(),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun GoalProgressBar(goal: Goal) {
    val animatedProgress by animateFloatAsState(
        targetValue = goal.progress.coerceIn(0f, 1f),
        animationSpec = tween(750),
        label = "analyticsGoalProgress"
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                goal.title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )

            Text(
                "${(goal.progress * 100).roundToInt()}%",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            strokeCap = StrokeCap.Round
        )
    }

    Spacer(Modifier.height(10.dp))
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
private fun TaskReportStatus(
    task: GoalTask,
    now: LocalDateTime,
    warningDays: Int
) {
    val (label, color) = when {
        task.completed -> "Выполнена" to reportCompletedColor
        isOverdue(task.deadline, task.deadlineTime, now) ->
            "Просрочена" to reportOverdueColor
        task.deadline == null -> "Без срока" to reportRemainingColor
        ChronoUnit.DAYS.between(now.toLocalDate(), task.deadline) <= warningDays ->
            "Скоро срок" to reportPausedColor
        else -> "В срок" to reportInProgressColor
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.13f))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun GoalReportItem(
    goal: Goal,
    deadlineTasks: List<IndexedValue<GoalTask>>
) {
    val completedTasks = goal.tasks.count { it.completed }
    // Процент выполнения рассчитывается по всем задачам цели,
    // а список этапов ограничен сроками выбранного отчётного периода.
    val currentTaskIndex = goal.tasks.indexOfFirst { !it.completed }
    val now = LocalDateTime.now()
    val warningDays = SettingsProvider.getProperty("cyan_int") ?: 3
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

            if (deadlineTasks.isEmpty()) {
                Text(
                    if (goal.tasks.isEmpty()) {
                        "Для цели пока не добавлены этапы."
                    } else {
                        "Нет этапов со сроком выполнения в выбранном периоде."
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    deadlineTasks.forEach { indexedTask ->
                        val index = indexedTask.index
                        val task = indexedTask.value
                        val isCurrent = index == currentTaskIndex
                        val taskColor = if (task.completed) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${index + 1}. ${task.title}",
                                    modifier = Modifier.weight(1f),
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

                                Spacer(Modifier.width(8.dp))
                                TaskReportStatus(
                                    task = task,
                                    now = now,
                                    warningDays = warningDays
                                )
                            }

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
@Composable
private fun ExportDialog(
    onDismiss: () -> Unit,
    onExport: (format: ExportFormat) -> Unit
) {
    var selectedFormat by remember { mutableStateOf(ExportFormat.JSON) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Экспорт данных")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Выберите формат файла для экспорта:"
                )

                ExportFormat.entries.forEach { format ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = selectedFormat == format,
                                onClick = { selectedFormat = format }
                            )
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedFormat == format,
                            onClick = { selectedFormat = format }
                        )

                        Spacer(Modifier.width(8.dp))

                        Column {
                            Text(format.title)
                            Text(
                                format.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onExport(selectedFormat) }
            ) {
                Text("Экспортировать")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

private enum class ExportFormat(
    val title: String,
    val description: String
) {
    JSON(
        title = "JSON",
        description = "Для резервного копирования и восстановления"
    ),
    CSV(
        title = "CSV",
        description = "Для просмотра в электронных таблицах"
    )
}

private fun exportReport(
    goals: List<Goal>,
    format: ExportFormat
) {
    val chooser = JFileChooser().apply {
        dialogTitle = "Экспорт отчёта Splanner"
        isAcceptAllFileFilterUsed = false
        when (format) {
            ExportFormat.JSON -> {
                fileFilter = FileNameExtensionFilter("JSON (*.json)", "json")
                selectedFile = File("splanner-report.json")
            }
            ExportFormat.CSV -> {
                fileFilter = FileNameExtensionFilter("CSV (*.csv)", "csv")
                selectedFile = File("splanner-report.csv")
            }
        }
    }

    if (chooser.showSaveDialog(null) != JFileChooser.APPROVE_OPTION) return

    val extension = if (format == ExportFormat.JSON) ".json" else ".csv"
    val selectedFile = chooser.selectedFile
    val outputFile = if (selectedFile.name.endsWith(extension, ignoreCase = true)) {
        selectedFile
    } else {
        File(selectedFile.parentFile, selectedFile.name + extension)
    }

    val content = when (format) {
        ExportFormat.JSON -> Json {
            prettyPrint = true
            encodeDefaults = true
        }.encodeToString(goals)

        ExportFormat.CSV -> buildString {
            appendLine("Тип;Цель;Описание цели;Срок цели;Статус;Задача;Описание задачи;Срок задачи;Выполнена")
            //append('\uFEFF') UTF-8
            goals.forEach { goal ->
                val goalStatus = when (goal.state) {
                    GoalState.NOT_STARTED -> "Не начата"
                    GoalState.IN_PROGRESS -> "Активна"
                    GoalState.PAUSED -> "Приостановлена"
                    GoalState.COMPLETED -> "Завершена"
                    GoalState.CANCELLED -> "Отменена"
                    else -> "Неизвестно"
                }
                val goalDeadline = goal.deadline?.toString().orEmpty()
                if (goal.tasks.isEmpty()) {
                    appendLine(
                        listOf(
                            "Цель", goal.title, goal.description, goalDeadline,
                            goalStatus, "", "", "", ""
                        ).joinToString(";") { csvEscape(it) }
                    )
                } else {
                    goal.tasks.forEach { task ->
                        appendLine(
                            listOf(
                                "Задача", goal.title, goal.description, goalDeadline,
                                goalStatus, task.title, task.description,
                                task.deadline?.toString().orEmpty(),
                                if (task.completed) "Да" else "Нет"
                            ).joinToString(";") { csvEscape(it) }
                        )
                    }
                }
            }
        }
    }

    val outputContent = if (format == ExportFormat.CSV) "\uFEFF$content" else content
    outputFile.writeText(outputContent, Charsets.UTF_8)
}

private fun csvEscape(value: String): String =
    "\"" + value.replace("\"", "\"\"") + "\""
