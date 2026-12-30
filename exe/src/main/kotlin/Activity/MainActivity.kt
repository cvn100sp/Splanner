
package com.windows.splanner

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Addchart
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.Boolean
import kotlin.Int
import kotlin.OptIn
import kotlin.String
import kotlin.Unit
import kotlin.apply
import kotlin.collections.all
import kotlin.collections.any
import kotlin.collections.chunked
import kotlin.collections.count
import kotlin.collections.emptyList
import kotlin.collections.filter
import kotlin.collections.filterNot
import kotlin.collections.find
import kotlin.collections.firstOrNull
import kotlin.collections.forEach
import kotlin.collections.getOrNull
import kotlin.collections.indexOfFirst
import kotlin.collections.isEmpty
import kotlin.collections.isNotEmpty
import kotlin.collections.lastIndex
import kotlin.collections.listOf
import kotlin.collections.map
import kotlin.collections.maxOfOrNull
import kotlin.collections.minus
import kotlin.collections.none
import kotlin.collections.plus
import kotlin.collections.reversed
import kotlin.collections.sortedBy
import kotlin.collections.sortedWith
import kotlin.collections.toMutableList
import kotlin.compareTo
import kotlin.invoke
import kotlin.let
import kotlin.map
import kotlin.onFailure
import kotlin.onSuccess
import kotlin.plus
import kotlin.run
import kotlin.runCatching
import kotlin.sequences.all
import kotlin.sequences.any
import kotlin.sequences.count
import kotlin.sequences.filter
import kotlin.sequences.filterNot
import kotlin.sequences.find
import kotlin.sequences.indexOfFirst
import kotlin.sequences.map
import kotlin.sequences.maxOfOrNull
import kotlin.sequences.minus
import kotlin.sequences.plus
import kotlin.sequences.toMutableList
import kotlin.text.all
import kotlin.text.any
import kotlin.text.compareTo
import kotlin.text.contains
import kotlin.text.count
import kotlin.text.filter
import kotlin.text.filterNot
import kotlin.text.find
import kotlin.text.format
import kotlin.text.get
import kotlin.text.getOrNull
import kotlin.text.ifBlank
import kotlin.text.indexOfFirst
import kotlin.text.isBlank
import kotlin.text.isEmpty
import kotlin.text.isNotBlank
import kotlin.text.isNotEmpty
import kotlin.text.lastIndex
import kotlin.text.lowercase
import kotlin.text.map
import kotlin.text.maxOfOrNull
import kotlin.text.orEmpty
import kotlin.text.toMutableList
import kotlin.text.trim
import kotlin.to

private var currentTaskWindow: Goal? by mutableStateOf(null)
var currentSelection by mutableStateOf(1)
private var currentTaskWindowMode by mutableStateOf(1)
var notificationTaskToEditId by mutableStateOf<Int?>(null)

internal var appMessage: ((String) -> Unit)? = null
var mainSearchFocusRequest by mutableStateOf(0)

private fun mainWallpaperTextColor(theme: Int): Color = when (theme) {
    1 -> Color(0xFFF7F4FF) // светлый текст на тёмных фиолетовых обоях
    2 -> Color(0xFF59300F) // тёмно-коричневый на светлых тёплых обоях
    3 -> Color(0xFF21102B) // почти чёрный сливовый для контраста на светлых обоях
    4 -> Color(0xFF29256E) // тёмно-синий на светлом фоне
    else -> Color(0xFF29256E)
}

private fun mainWallpaperSecondaryTextColor(theme: Int): Color =
    if (theme == 3) mainWallpaperTextColor(theme)
    else mainWallpaperTextColor(theme).copy(alpha = 0.78f)

private val timeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm")

private fun getDeadlineDateTime(
    date: LocalDate?,
    time: LocalTime?
): LocalDateTime? {
    return date?.atTime(time ?: LocalTime.of(12, 0))
}


fun openGoalFromNotification(goalId: Int) {
    openNotificationGoal(goalId, null)
}

fun openTaskFromNotification(goalId: Int, taskId: Int) {
    openNotificationGoal(goalId, taskId)
}

private fun openNotificationGoal(goalId: Int, taskId: Int?) {
    val goal = GoalStorage.load().firstOrNull { it.id == goalId } ?: run {
        showMessage("Связанная цель больше не существует")
        return
    }

    if (taskId != null && goal.tasks.none { it.id == taskId }) {
        showMessage("Связанная задача больше не существует")
        return
    }

    notificationTaskToEditId = taskId
    currentTaskWindow = goal
    currentTaskWindowMode = 1
    currentSelection = 0
    goalsRefreshKey++
}

fun showMessage(message: String) {
    appMessage?.invoke(message) ?: println(message)
}

@Composable
fun MainScreen(
    onBack: () -> Unit,
    onSecureIntent: suspend () -> Int,
    onTrustedFolderOpened: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var authenticationError by remember { mutableStateOf<String?>(null) }

    if (authenticationError != null) {
        AlertDialog(
            onDismissRequest = { authenticationError = null },
            title = { Text("Доступ не получен") },
            text = { Text(authenticationError.orEmpty()) },
            dismissButton = {
                TextButton(onClick = { authenticationError = null }) {
                    Text("Закрыть")
                }
            },
            confirmButton = {
                TextButton(onClick = { 
                    authenticationError = null
                    ProcessBuilder("explorer.exe", "ms-settings:signinoptions").start()
                }) {
                    Text("Перейти к настройке")
                }
            }
        )
    }

    SideEffect {
        appMessage = { message ->
            scope.launch {
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    var sortMode by remember {
        mutableStateOf(GoalSort.DEFAULT)
    }

    var isAscending by remember {
        mutableStateOf(false)
    }

    var searchQuery by remember {
        mutableStateOf("")
    }
    val searchFocusRequester = remember { FocusRequester() }
    LaunchedEffect(mainSearchFocusRequest) {
        if (mainSearchFocusRequest > 0) {
            searchFocusRequester.requestFocus()
        }
    }

    var statusFilter by remember {
        mutableStateOf<Int?>(null)
    }

    var deadlineFilter by remember {
        mutableStateOf(GoalDeadlineFilter.ALL)
    }

    var showEmptyTrashConfirmation by remember {
        mutableStateOf(false)
    }

    val wallpaper = SettingsProvider.wallpaperTheme
    val wallpaperButtonStyle = UX.wallpaperButtonStyle(wallpaper)
    val wallpaperTextColor = mainWallpaperTextColor(wallpaper)

    val wallpaperPath = when (wallpaper) {
        2 -> "/drawable/theme_2.jpeg"
        3 -> "/drawable/theme_3.jpeg"
        4 -> "/drawable/theme_4.jpeg"
        else -> "/drawable/theme_1.jpeg"
    }

    val wallpaperBitmap = remember(wallpaper) {
        loadWallpaper(wallpaperPath)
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

        Row(
            modifier = Modifier.fillMaxSize()
        ) {
            // Боковое меню
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(UX.MenuDpVal)
                    .background(Color.Transparent),
                contentAlignment = Alignment.TopStart
            ) {
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    horizontalAlignment = Alignment.Start,
                    verticalArrangement = Arrangement.Top
                ) {
                    UX.transparentButtonWithImage(
                        "Назад",
                        wallpaperButtonStyle.contentColor,
                        Icons.Default.ArrowBackIosNew,
                        containerColor = wallpaperButtonStyle.containerColor
                    ) {
                        onBack()
                    }

                    Text(
                        text = "Меню",
                        fontSize = 24.sp,
                        color = wallpaperTextColor,
                        modifier = Modifier
                            .width(UX.MenuDpVal)
                            .padding(16.dp),
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.padding(20.dp))

                    UX.SectionButton(
                        "Активные цели",
                        MaterialTheme.colorScheme.primary,
                        currentSelection == 1
                    ) {
                        currentSelection = 1
                        currentTaskWindow = null
                    }

                    Spacer(modifier = Modifier.padding(8.dp))

                    UX.SectionButton(
                        "Архив",
                        MaterialTheme.colorScheme.primary,
                        currentSelection == 2
                    ) {
                        currentSelection = 2
                        currentTaskWindow = null
                    }

                    Spacer(modifier = Modifier.padding(8.dp))

                    UX.SectionButton(
                        "Корзина",
                        MaterialTheme.colorScheme.primary,
                        currentSelection == 3
                    ) {
                        currentSelection = 3
                        currentTaskWindow = null
                    }
                    Spacer(modifier=Modifier.weight(1f))

                    Box(
                        modifier = Modifier
                            .width(220.dp)
                            .height(185.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        UX.TrustedFolderButton(
                            authenticate = onSecureIntent,
                            onAuthorized = onTrustedFolderOpened,
                            onAuthenticationFailed = { status ->
                                authenticationError = when (status) {
                                    1, 2 -> "Windows Hello не настроен для этого пользователя."
                                    3 -> "Windows Hello отключён системной политикой."
                                    4 -> "Устройство Windows Hello занято. Попробуйте позже."
                                    5 -> "Количество попыток аутентификации исчерпано."
                                    6 -> "Авторизация отменена."
                                    else -> "Не удалось выполнить проверку Windows Hello (код: $status)."
                                }
                            }
                        )
                    }
                    Spacer(modifier=Modifier.padding(bottom = 10.dp))
                }
            }

            // Основная область
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentAlignment = Alignment.TopStart
            ) {
                AnimatedContent(
                    targetState = currentSelection == 0,
                    transitionSpec = {
                        if (targetState) {
                            (
                                    slideInHorizontally(
                                        initialOffsetX = { it / 4 },
                                        animationSpec = tween(350)
                                    ) + fadeIn(
                                        animationSpec = tween(350)
                                    )
                                    ) togetherWith (
                                    fadeOut(
                                        animationSpec = tween(200)
                                    )
                                    )
                        } else {
                            (
                                    slideInHorizontally(
                                        initialOffsetX = { -it / 4 },
                                        animationSpec = tween(350)
                                    ) + fadeIn(
                                        animationSpec = tween(350)
                                    )
                                    ) togetherWith (
                                    slideOutHorizontally(
                                        targetOffsetX = { it / 4 },
                                        animationSpec = tween(250)
                                    ) + fadeOut(
                                        animationSpec = tween(250)
                                    )
                                    )
                        }
                    },
                    label = "GoalScreenAnimation"
                ) { isGoalOpened ->

                    if (isGoalOpened) {
                        CompositionLocalProvider(LocalContentColor provides wallpaperTextColor) {
                            selected_task_foreground_window(
                                onBack = {
                                currentSelection = currentTaskWindowMode
                                    currentTaskWindow = null
                                }
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize()
                        ) {
                            when (currentSelection) {
                                1, 2, 3 -> {
                                    selection_tasks(
                                        mode = currentSelection,
                                        sortMode = sortMode,
                                        isAscending = isAscending,
                                        statusFilter = statusFilter,
                                        deadlineFilter = deadlineFilter,
                                        searchQuery = searchQuery
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(UX.HeaderDpVal)
                                    .padding(6.dp),
                                horizontalArrangement = Arrangement.Start,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SortDropdownMenu(
                                    selectedSort = sortMode,
                                    isAscending = isAscending,
                                    onSortSelected = { sort, ascending ->
                                        sortMode = sort
                                        isAscending = ascending
                                    }
                                )

                                Spacer(Modifier.width(8.dp))

                                FilterDropdownMenu(
                                    selectedStatus = statusFilter,
                                    selectedDeadline = deadlineFilter,
                                    onStatusSelected = {
                                        statusFilter = it
                                    },
                                    onDeadlineSelected = {
                                        deadlineFilter = it
                                    }
                                )

                                Spacer(Modifier.width(12.dp))

                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = {
                                        searchQuery = it
                                    },
                                    modifier = Modifier
                                        .focusRequester(searchFocusRequester)
                                        .weight(1f)
                                        .height(48.dp)
                                        .border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outline,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .padding(horizontal = 8.dp),
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = wallpaperTextColor
                                    ),
                                    cursorBrush = SolidColor(
                                        MaterialTheme.colorScheme.primary
                                    ),
                                    decorationBox = { innerTextField ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = "Поиск",
                                                tint = wallpaperTextColor
                                            )

                                            Spacer(Modifier.width(8.dp))

                                            Box(Modifier.weight(1f)) {
                                                if (searchQuery.isEmpty()) {
                                                    Text(
                                                        "Поиск...",
                                                        color = wallpaperTextColor.copy(alpha = 0.72f)
                                                    )
                                                }

                                                innerTextField()
                                            }
                                        }
                                    }
                                )
                                Spacer(modifier=Modifier.padding(8.dp))
                                NotificationCenterButton()
                                var buttonName = ""
                                var buttonIcon: ImageVector =
                                    Icons.Default.Archive
                                var clickHandle: () -> Unit = {}

                                when (currentSelection) {
                                    1 -> {
                                        buttonName = "Создать"
                                        buttonIcon = Icons.Default.Addchart
                                        clickHandle = {
                                            addTaskAcctivity()
                                        }
                                    }

                                    2 -> {
                                        buttonName = "Восстановить все"
                                        buttonIcon = Icons.Default.Archive
                                        clickHandle = {
                                            showMessage("Восстановлены все задачи")
                                            restoreAllArchivedGoals()
                                        }
                                    }

                                    3 -> {
                                        buttonName = "Очистить корзину"
                                        buttonIcon = Icons.Default.DeleteForever
                                        clickHandle = {
                                            showEmptyTrashConfirmation = true
                                        }
                                    }
                                }

                                UX.LiquidGlassButton(
                                    buttonName,
                                    buttonIcon,
                                    clickHandle
                                )
                            }
                        }
                    }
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

    EmptyTrashConfirmationDialog(
        show = showEmptyTrashConfirmation,
        onDismiss = {
            showEmptyTrashConfirmation = false
        },
        onConfirm = {
            emptyTrash()
            showEmptyTrashConfirmation = false
            goalsRefreshKey++
        }
    )

    if (showAddGoalDialog) {
        AddGoalDialog(
            onDismiss = {
                showAddGoalDialog = false
            }
        )
    }

    DeleteConfirmationDialog()
}


@Composable
fun selection_tasks(
    mode: Int,
    sortMode: GoalSort,
    isAscending: Boolean,
    statusFilter: Int?,
    deadlineFilter: GoalDeadlineFilter,
    searchQuery: String
) {
    val sideButtonStyle = UX.wallpaperButtonStyle(SettingsProvider.wallpaperTheme)

    var openedGoalId by remember(mode) {
        mutableStateOf<Int?>(null)
    }

    val goals = remember(mode, goalsRefreshKey) {
        when (mode) {
            1 -> GoalStorage.load()
            2 -> GoalArchiveStorage.load()
            3 -> GoalTrashedStorage.load()
            else -> emptyList()
        }
    }

    // Локальный порядок активных целей.
    var reorderedGoals by remember(mode, goalsRefreshKey) {
        mutableStateOf(goals)
    }

    val goalFolders = remember(mode, goalsRefreshKey) {
        if (mode == 1) GoalsDatabase.loadGoalFolders() else emptyList()
    }
    var openedGoalFolderId by remember(mode) { mutableStateOf<Int?>(null) }
    var showGoalFolderDialog by remember(mode) { mutableStateOf(false) }
    var goalFolderName by remember(mode) { mutableStateOf("") }
    var editingGoalFolderId by remember(mode) { mutableStateOf<Int?>(null) }

    val hasHiddenCompletedGoals =
        SettingsProvider.getProperty("show_completed") == 0 &&
                goals.any { it.state == GoalState.COMPLETED }

    // Ручная сортировка доступна только без фильтров.
    val canReorder =
        mode != 3 &&
                sortMode == GoalSort.DEFAULT &&
                searchQuery.isBlank() &&
                statusFilter == null &&
                deadlineFilter == GoalDeadlineFilter.ALL &&
                !hasHiddenCompletedGoals

    val sourceGoals = if (canReorder) reorderedGoals else goals

    val searchedGoals = sourceGoals.filter { goal ->
        val query = searchQuery.trim()

        query.isEmpty() ||
                goal.title.contains(query, ignoreCase = true) ||
                goal.description.contains(query, ignoreCase = true) ||
                goal.tasks.any { task ->
                    task.title.contains(query, ignoreCase = true) ||
                            task.description.contains(query, ignoreCase = true)
                }
    }

    val filteredGoals = searchedGoals.filter { goal ->
        val matchesStatus =
            statusFilter == null || goal.state == statusFilter

        val matchesDeadline = when (deadlineFilter) {
            GoalDeadlineFilter.ALL -> true

            GoalDeadlineFilter.OVERDUE -> {
                isOverdue(
                    goal.deadline,
                    goal.deadlineTime,
                    LocalDateTime.now()
                )
            }

            GoalDeadlineFilter.WITH_DEADLINE ->
                goal.deadline != null

            GoalDeadlineFilter.WITHOUT_DEADLINE ->
                goal.deadline == null
        }

        matchesStatus && matchesDeadline
    }

    var sortedGoals = when (sortMode) {
        GoalSort.DEFAULT -> filteredGoals

        GoalSort.TITLE ->
            filteredGoals.sortedBy {
                it.title.lowercase()
            }

        GoalSort.DEADLINE_ASC ->
            filteredGoals.sortedWith(
                compareBy<Goal> { it.deadline == null }
                    .thenBy { it.deadline }
            )

        GoalSort.DEADLINE_DESC ->
            filteredGoals.sortedWith(
                compareBy<Goal> { it.deadline == null }
                    .thenByDescending { it.deadline }
            )

        GoalSort.PROGRESS ->
            filteredGoals.sortedBy {
                it.progress
            }
    }

    if (sortMode != GoalSort.DEFAULT && !isAscending) {
        sortedGoals = sortedGoals.reversed()
    }

    val visibleGoals = when (
        SettingsProvider.getProperty("show_completed")
    ) {
        0 -> sortedGoals.filterNot {
            it.state == GoalState.COMPLETED
        }

        else -> sortedGoals
    }
    val displayedGoals = if (mode == 1) visibleGoals.filter { it.folderId == null } else visibleGoals
    val folderChoices = goalFolders.map { it.id to it.name }

    if (showGoalFolderDialog) {
        AlertDialog(
            onDismissRequest = { showGoalFolderDialog = false },
            title = {
                Text(if (editingGoalFolderId == null) "Новая папка" else "Переименовать папку")
            },
            text = {
                OutlinedTextField(
                    value = goalFolderName,
                    onValueChange = { goalFolderName = it },
                    singleLine = true,
                    label = { Text("Название") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching {
                        val id = editingGoalFolderId
                        if (id == null) GoalsDatabase.createGoalFolder(goalFolderName)
                        else GoalsDatabase.renameGoalFolder(id, goalFolderName)
                    }.onSuccess {
                        showGoalFolderDialog = false
                        goalsRefreshKey++
                    }.onFailure {
                        showMessage(it.message ?: "Не удалось сохранить папку")
                    }
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showGoalFolderDialog = false }) { Text("Отмена") }
            }
        )
    }

    val listState = rememberLazyListState()
    val scrollAnimation = remember { Animatable(0f) }
    val scrollScope = rememberCoroutineScope()
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = UX.HeaderDpVal)
            .pointerInput(listState) {
                var flingJob: Job? = null

                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()

                        if (event.type == PointerEventType.Scroll) {
                            val delta = event.changes
                                .firstOrNull()
                                ?.scrollDelta
                                ?.y ?: 0f

                            if (delta != 0f) {
                                flingJob?.cancel()

                                flingJob = scrollScope.launch {
                                    scrollAnimation.snapTo(0f)

                                    var previousValue = 0f

                                    scrollAnimation.animateDecay(
                                        initialVelocity = delta * 3000f,
                                        animationSpec = exponentialDecay()
                                    ) {
                                        val difference = value - previousValue
                                        previousValue = value

                                        listState.dispatchRawDelta(difference)
                                    }
                                }
                            }
                        }
                    }
                }
            },
        state = listState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (mode == 1) {
            item(key = "springboard-goal-folders") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Папки",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = mainWallpaperTextColor(SettingsProvider.wallpaperTheme)
                        )
                        Spacer(Modifier.weight(1f))
                        OutlinedButton(
                            onClick = {
                                editingGoalFolderId = null
                                goalFolderName = ""
                                showGoalFolderDialog = true
                            },
                            colors = if (SettingsProvider.wallpaperTheme == 4) {
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color(0xFF29256E),
                                    contentColor = Color(0xFFFFF8F0)
                                )
                            } else {
                                ButtonDefaults.outlinedButtonColors()
                            }
                        ) {
                            Text("+ Новая папка")
                        }
                    }
                    goalFolders.chunked(4).forEach { folderRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            folderRow.forEach { folder ->
                                UX.SpringBoardFolderTile(
                                    name = folder.name,
                                    itemCount = visibleGoals.count { it.folderId == folder.id },
                                    onOpen = { openedGoalFolderId = folder.id },
                                    onRename = {
                                        editingGoalFolderId = folder.id
                                        goalFolderName = folder.name
                                        showGoalFolderDialog = true
                                    },
                                    onDelete = {
                                        runCatching {
                                            GoalsDatabase.deleteGoalFolder(folder.id)
                                        }.onSuccess {
                                            if (openedGoalFolderId == folder.id) openedGoalFolderId = null
                                            goalsRefreshKey++
                                        }.onFailure {
                                            showMessage(it.message ?: "Не удалось удалить папку")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        items(
            items = displayedGoals,
            key = { goal -> goal.id }
        ) { goal ->

            val currentIndex = displayedGoals.indexOfFirst {
                it.id == goal.id
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(
                        placementSpec = spring(
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.weight(1f)
                ) {
                    SwipeGoalCard(
                        goal,
                        openedGoalId == goal.id,

                        { opened ->
                            if (opened) {
                                openedGoalId = goal.id
                            } else if (openedGoalId == goal.id) {
                                openedGoalId = null
                            }
                        },

                        {
                            currentTaskWindow = goal
                            currentTaskWindowMode = mode
                            currentSelection = 0
                        },

                        {
                            when (mode) {
                                1 -> {
                                    archiveGoal(goal.id)
                                    openedGoalId = null
                                    goalsRefreshKey++
                                }

                                else -> {
                                    restoreGoal(goal.id, mode)
                                    openedGoalId = null
                                    goalsRefreshKey++
                                }
                            }
                        },

                        {
                            when (mode) {
                                3 -> {
                                    deleteGoal(goal.id, mode)
                                }

                                else -> {
                                    trashGoal(goal.id, mode)
                                    goalsRefreshKey++
                                }
                            }

                            openedGoalId = null
                        },

                        {
                            copyGoal(goal.id)
                            goalsRefreshKey++
                        },

                        mode != 1,

                        onStateChange = { newState ->
                            if (
                                newState == GoalState.COMPLETED &&
                                (goal.tasks.isEmpty() ||
                                        goal.tasks.any { !it.completed })
                            ) {
                                showMessage("Не все задачи выполнены!")
                            } else {
                                val updatedGoal = goal.copy(
                                    state = newState
                                )

                                saveGoal(updatedGoal, mode)

                                goalsRefreshKey++
                                openedGoalId = null
                            }
                        }
                    )
                }

                if (mode == 1 && goalFolders.isNotEmpty()) {
                    UX.FolderAssignmentMenu(
                        currentFolderId = goal.folderId,
                        folders = folderChoices,
                        onMove = { folderId ->
                            runCatching {
                                GoalStorage.save(
                                    GoalStorage.load().map {
                                        if (it.id == goal.id) it.copy(folderId = folderId) else it
                                    }
                                )
                                goalsRefreshKey++
                            }.onFailure {
                                showMessage(it.message ?: "Не удалось переместить цель")
                            }
                        }
                    )
                }

                if (canReorder) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        IconButton(
                            modifier = Modifier.background(sideButtonStyle.containerColor, CircleShape),
                            enabled = currentIndex > 0,
                            onClick = {
                                if (currentIndex > 0) {
                                    val updated = reorderedGoals.toMutableList()
                                    val rootIndices = updated.indices.filter {
                                        mode != 1 || updated[it].folderId == null
                                    }
                                    val rootGoals = rootIndices.map { updated[it] }.toMutableList()
                                    val moved = rootGoals.removeAt(currentIndex)
                                    rootGoals.add(currentIndex - 1, moved)
                                    rootIndices.forEachIndexed { index, sourceIndex ->
                                        updated[sourceIndex] = rootGoals[index]
                                    }

                                    reorderedGoals = updated
                                    when (mode) {
                                        1 -> GoalStorage.save(updated)
                                        2 -> GoalArchiveStorage.save(updated)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowUp,
                                contentDescription = "Переместить вверх",
                                tint = sideButtonStyle.contentColor
                            )
                        }

                        IconButton(
                            modifier = Modifier.background(sideButtonStyle.containerColor, CircleShape),
                            enabled = currentIndex < reorderedGoals.lastIndex,
                            onClick = {
                                if (currentIndex < reorderedGoals.lastIndex) {
                                    val updated = reorderedGoals.toMutableList()
                                    val rootIndices = updated.indices.filter {
                                        mode != 1 || updated[it].folderId == null
                                    }
                                    val rootGoals = rootIndices.map { updated[it] }.toMutableList()
                                    val moved = rootGoals.removeAt(currentIndex)
                                    rootGoals.add(currentIndex + 1, moved)
                                    rootIndices.forEachIndexed { index, sourceIndex ->
                                        updated[sourceIndex] = rootGoals[index]
                                    }

                                    reorderedGoals = updated
                                    when (mode) {
                                        1 -> GoalStorage.save(updated)
                                        2 -> GoalArchiveStorage.save(updated)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.KeyboardArrowDown,
                                contentDescription = "Переместить вниз",
                                tint = sideButtonStyle.contentColor
                            )
                        }
                    }
                }
            }
        }
    }

    val openedGoalFolder = openedGoalFolderId?.let { id ->
        goalFolders.firstOrNull { it.id == id }
    }
    if (openedGoalFolder != null) {
        UX.SpringBoardFolderWindow(
            title = openedGoalFolder.name,
            onDismiss = { openedGoalFolderId = null }
        ) {
            val folderGoals = visibleGoals.filter { it.folderId == openedGoalFolder.id }
            if (folderGoals.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Папка пуста", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 175.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(folderGoals, key = { it.id }) { folderGoal ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    openedGoalFolderId = null
                                    currentTaskWindow = folderGoal
                                    currentTaskWindowMode = mode
                                    currentSelection = 0
                                },
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        folderGoal.title,
                                        modifier = Modifier.weight(1f),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2
                                    )
                                    UX.FolderAssignmentMenu(
                                        currentFolderId = folderGoal.folderId,
                                        folders = folderChoices,
                                        onMove = { folderId ->
                                            runCatching {
                                                GoalStorage.save(
                                                    GoalStorage.load().map {
                                                        if (it.id == folderGoal.id) it.copy(folderId = folderId) else it
                                                    }
                                                )
                                                goalsRefreshKey++
                                            }.onFailure {
                                                showMessage(it.message ?: "Не удалось переместить цель")
                                            }
                                        }
                                    )
                                }
                                Text(
                                    folderGoal.description.ifBlank { "Нет описания" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3
                                )
                                LinearProgressIndicator(
                                    progress = { folderGoal.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    "${folderGoal.tasks.count { it.completed }}/${folderGoal.tasks.size} задач",
                                    style = MaterialTheme.typography.labelSmall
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
fun selected_task_foreground_window(
    onBack: () -> Unit
) {
    val initialGoal = currentTaskWindow

    if (initialGoal == null) {
        Text("Цель не выбрана")
        return
    }

    var editedGoal by remember(initialGoal.id) {
        mutableStateOf(initialGoal)
    }
    var originalGoal by remember(initialGoal.id) {
        mutableStateOf(initialGoal)
    }

    var isEditing by remember(initialGoal.id) {
        mutableStateOf(false)
    }
    var showExitDialog by remember(initialGoal.id) {
        mutableStateOf(false)
    }
    var exitAfterDialog by remember {
        mutableStateOf(false)
    }

    val hasChanges = editedGoal != originalGoal

    fun updateGoal(updated: Goal) {
        editedGoal = updated

        if (!isEditing) {
            currentTaskWindow = updated
            saveGoal(updated, currentTaskWindowMode)
        }
    }

    val goal = editedGoal

    val taskFolders = remember(initialGoal.id, goalsRefreshKey, currentTaskWindowMode) {
        if (currentTaskWindowMode == 1) GoalsDatabase.loadTaskFolders(initialGoal.id) else emptyList()
    }
    var openedTaskFolderId by remember(initialGoal.id) { mutableStateOf<Int?>(null) }
    var showTaskFolderDialog by remember(initialGoal.id) { mutableStateOf(false) }
    var taskFolderName by remember(initialGoal.id) { mutableStateOf("") }
    var editingTaskFolderId by remember(initialGoal.id) { mutableStateOf<Int?>(null) }
    val taskFolderChoices = taskFolders.map { it.id to it.name }

    fun toggleFolderTask(task: GoalTask, checked: Boolean) {
        val taskIndex = goal.tasks.indexOfFirst { it.id == task.id }
        if (checked && taskIndex > 0 && !goal.tasks[taskIndex - 1].completed) {
            showMessage("Сначала выполните предыдущую задачу")
            return
        }
        // Для задач внутри папок разрешено снимать отметку
        // независимо от состояния следующей задачи.

        val updatedTasks = goal.tasks.map {
            if (it.id == task.id) {
                it.copy(
                    completed = checked,
                    completedAt = if (checked) LocalDateTime.now() else null
                )
            } else it
        }
        val allCompleted = updatedTasks.isNotEmpty() && updatedTasks.all { it.completed }
        val anyCompleted = updatedTasks.any { it.completed }
        val newState = when {
            goal.state == GoalState.CANCELLED -> GoalState.CANCELLED
            allCompleted && SettingsProvider.getProperty("auto_complete") != 0 -> GoalState.COMPLETED
            !anyCompleted && goal.state != GoalState.NOT_STARTED -> GoalState.NOT_STARTED
            anyCompleted && goal.state != GoalState.PAUSED -> GoalState.IN_PROGRESS
            else -> goal.state
        }
        val updatedGoal = goal.copy(tasks = updatedTasks, state = newState)
        if (currentTaskWindowMode == 1) {
            GoalsDatabase.updateTaskCompletion(
                initialGoal.id,
                task.id,
                checked,
                if (checked) updatedTasks.first { it.id == task.id }.completedAt else null,
                newState,
                currentTaskWindowMode
            )
            editedGoal = updatedGoal
            currentTaskWindow = updatedGoal
        } else {
            updateGoal(updatedGoal)
        }
        if (allCompleted && goal.state != GoalState.COMPLETED && newState == GoalState.COMPLETED) {
            showMessage("Цель достигнута. Отличная работа!")
        }
        goalsRefreshKey++
    }

    if (showTaskFolderDialog) {
        AlertDialog(
            onDismissRequest = { showTaskFolderDialog = false },
            title = {
                Text(if (editingTaskFolderId == null) "Новая папка задач" else "Переименовать папку")
            },
            text = {
                OutlinedTextField(
                    value = taskFolderName,
                    onValueChange = { taskFolderName = it },
                    singleLine = true,
                    label = { Text("Название") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    runCatching {
                        val id = editingTaskFolderId
                        if (id == null) GoalsDatabase.createTaskFolder(initialGoal.id, taskFolderName)
                        else GoalsDatabase.renameTaskFolder(id, initialGoal.id, taskFolderName)
                    }.onSuccess {
                        showTaskFolderDialog = false
                        goalsRefreshKey++
                    }.onFailure {
                        showMessage(it.message ?: "Не удалось сохранить папку")
                    }
                }) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showTaskFolderDialog = false }) { Text("Отмена") }
            }
        )
    }

    val openedTaskFolder = openedTaskFolderId?.let { id ->
        taskFolders.firstOrNull { it.id == id }
    }
    if (openedTaskFolder != null) {
        UX.SpringBoardFolderWindow(
            title = openedTaskFolder.name,
            onDismiss = { openedTaskFolderId = null }
        ) {
            val folderTasks = goal.tasks.filter { it.folderId == openedTaskFolder.id }
            if (folderTasks.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Папка пуста", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 175.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp),
                    contentPadding = PaddingValues(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(folderTasks, key = { it.id }) { folderTask ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = folderTask.completed,
                                        onCheckedChange = { checked ->
                                            toggleFolderTask(folderTask, checked)
                                        }
                                    )
                                    if (isEditing) {
                                        OutlinedTextField(
                                            value = folderTask.title,
                                            onValueChange = { value ->
                                                editedGoal = goal.copy(
                                                    tasks = goal.tasks.map {
                                                        if (it.id == folderTask.id) it.copy(title = value) else it
                                                    }
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                            label = { Text("Название задачи") },
                                            singleLine = true
                                        )
                                    } else {
                                        Text(
                                            folderTask.title,
                                            modifier = Modifier.weight(1f),
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2
                                        )
                                    }
                                    UX.FolderAssignmentMenu(
                                        currentFolderId = folderTask.folderId,
                                        folders = taskFolderChoices,
                                        onMove = { folderId ->
                                            runCatching {
                                                if (!isEditing) {
                                                    GoalsDatabase.moveTaskToFolder(
                                                        initialGoal.id,
                                                        folderTask.id,
                                                        folderId
                                                    )
                                                }
                                            }.onSuccess {
                                                val updatedGoal = editedGoal.copy(
                                                    tasks = editedGoal.tasks.map {
                                                        if (it.id == folderTask.id) it.copy(folderId = folderId) else it
                                                    }
                                                )
                                                editedGoal = updatedGoal
                                                if (!isEditing) currentTaskWindow = updatedGoal
                                                goalsRefreshKey++
                                            }.onFailure {
                                                showMessage(it.message ?: "Не удалось переместить задачу")
                                            }
                                        }
                                    )
                                }
                                if (isEditing) {
                                    OutlinedTextField(
                                        value = folderTask.description,
                                        onValueChange = { value ->
                                            editedGoal = goal.copy(
                                                tasks = goal.tasks.map {
                                                    if (it.id == folderTask.id) it.copy(description = value) else it
                                                }
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Описание задачи") },
                                        minLines = 2,
                                        maxLines = 4
                                    )
                                } else {
                                    Text(
                                        folderTask.description.ifBlank { "Нет описания" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 3
                                    )
                                }
                                Text(
                                    if (folderTask.completed) "Выполнена" else "Не выполнена",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(
                                        onClick = {
                                            shareTaskWithWindows(goal, folderTask)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = "Поделиться задачей"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    var stateExpanded by remember {
        mutableStateOf(false)
    }

    val goalStates = listOf(
        GoalState.NOT_STARTED to "Не начата",
        GoalState.IN_PROGRESS to "В процессе",
        GoalState.PAUSED to "Приостановлена",
        GoalState.COMPLETED to "Выполнена",
        GoalState.CANCELLED to "Отменена"
    )

    val stateName = goalStates
        .find { it.first == goal.state }
        ?.second ?: "Неизвестно"

    CompositionLocalProvider(
        LocalContentColor provides if (SettingsProvider.wallpaperTheme == 4) {
            Color(0xFFFFF8F0)
        } else {
            mainWallpaperTextColor(SettingsProvider.wallpaperTheme)
        }
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isEditing) {
                OutlinedTextField(
                    value = goal.title,
                    onValueChange = {
                        editedGoal = goal.copy(title = it)
                    },
                    label = {
                        Text("Название цели")
                    },
                    modifier = Modifier.weight(1f),
                    singleLine = true
                )
            } else {
                Text(
                    text = goal.title,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.width(12.dp))

            if (isEditing) {
                TextButton(
                    colors = if (SettingsProvider.wallpaperTheme == 4) {
                        ButtonDefaults.textButtonColors(
                            containerColor = Color(0xFF29256E),
                            contentColor = Color(0xFFFFF8F0)
                        )
                    } else {
                        ButtonDefaults.textButtonColors()
                    },
                    onClick = {
                        if (hasChanges) {
                            // Диалог открыт кнопкой «Отмена»:
                            // после отказа от изменений остаёмся в цели.
                            exitAfterDialog = false
                            showExitDialog = true
                        } else {
                            editedGoal = originalGoal
                            isEditing = false
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Cancel,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(2.dp))
                    Text("Отмена")
                }
            } else {
                TextButton(
                    colors = if (SettingsProvider.wallpaperTheme == 4) {
                        ButtonDefaults.textButtonColors(
                            containerColor = Color(0xFF29256E),
                            contentColor = Color(0xFFFFF8F0)
                        )
                    } else {
                        ButtonDefaults.textButtonColors()
                    },
                    onClick = {
                        originalGoal = currentTaskWindow ?: initialGoal
                        editedGoal = originalGoal
                        isEditing = true
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.EditNote,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(2.dp))
                    Text("Изменить")
                }
            }

            TextButton(
                colors = if (SettingsProvider.wallpaperTheme == 4) {
                    ButtonDefaults.textButtonColors(
                        containerColor = Color(0xFF29256E),
                        contentColor = Color(0xFFFFF8F0)
                    )
                } else {
                    ButtonDefaults.textButtonColors()
                },
                onClick = {
                    if (isEditing && hasChanges) {
                        // Диалог открыт кнопкой «Назад»:
                        // после сохранения или отказа закрываем цель.
                        exitAfterDialog = true
                        showExitDialog = true
                    } else {
                        onBack()
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBackIosNew,
                    contentDescription = null
                )
                Spacer(Modifier.width(2.dp))
                Text("Назад")
            }
        }

        if (isEditing) {
            OutlinedTextField(
                value = editedGoal.description,
                onValueChange = { newDescription ->
                    editedGoal = editedGoal.copy(
                        description = newDescription
                    )
                },
                label = {
                    Text("Описание")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                minLines = 1,
                maxLines = 4
            )
        } else {
            val descriptionScrollState = rememberScrollState()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(UX.DescriptionHeightIn),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(descriptionScrollState)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = goal.description,
                        modifier = Modifier.fillMaxWidth(),
                        fontSize = 15.sp
                    )
                }

                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(descriptionScrollState),
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(8.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {
            Column {
                Text(
                    text = "Статус",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(Modifier.padding(5.dp))

                Box {
                    Text(
                        text = stateName,
                        color = if (SettingsProvider.wallpaperTheme == 4) Color(0xFFFFF8F0) else mainWallpaperTextColor(SettingsProvider.wallpaperTheme),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                MaterialTheme.colorScheme.primary.copy(
                                    alpha = 0.12f
                                )
                            )
                            .clickable {
                                stateExpanded = true
                            }
                            .padding(
                                horizontal = 12.dp,
                                vertical = 6.dp
                            )
                    )

                    DropdownMenu(
                        expanded = stateExpanded,
                        onDismissRequest = {
                            stateExpanded = false
                        }
                    ) {
                        goalStates.forEach { (value, name) ->
                            val itemColor = when (value) {
                                GoalState.NOT_STARTED -> Color.Gray
                                GoalState.IN_PROGRESS -> Color(0xFF2196F3)
                                GoalState.PAUSED -> Color(0xFFFF9800)
                                GoalState.COMPLETED -> Color(0xFF4CAF50)
                                GoalState.CANCELLED -> Color(0xFFF44336)
                                else -> Color.Gray
                            }

                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = name,
                                        color = itemColor
                                    )
                                },
                                onClick = {
                                    if (
                                        value == GoalState.COMPLETED &&
                                        (goal.tasks.isEmpty() || goal.tasks.any { !it.completed })
                                    ) {
                                        showMessage("Не все задачи выполнены!")
                                    } else {
                                        updateGoal(
                                            editedGoal.copy(state = value)
                                        )

                                        goalsRefreshKey++
                                    }

                                    stateExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            CompositionLocalProvider(
                LocalContentColor provides if (SettingsProvider.wallpaperTheme == 4) Color(0xFFFFF8F0) else mainWallpaperTextColor(SettingsProvider.wallpaperTheme)
            ) {
            Column {
                Text(
                    text = "Срок выполнения",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )

                GoalDatePicker(
                    deadline = goal.deadline,
                    onDateSelected = { date ->
                        val time = goal.deadlineTime
                            ?: LocalTime.of(12, 0)

                        val dateTime = date.atTime(time)

                        when {
                            dateTime < LocalDateTime.now() -> {
                                showMessage(
                                    "Нельзя выбрать дату и время в прошлом"
                                )
                                false
                            }

                            goal.tasks.any { task ->
                                val taskDeadline = getDeadlineDateTime(
                                    task.deadline,
                                    task.deadlineTime
                                )

                                taskDeadline != null &&
                                        dateTime < taskDeadline
                            } -> {
                                showMessage(
                                    "Срок цели не может быть раньше срока одной из задач"
                                )
                                false
                            }

                            else -> {
                                updateGoal(
                                    goal.copy(
                                        deadline = date,
                                        deadlineTime = time
                                    )
                                )
                                true
                            }
                        }
                    }
                )

                var showGoalTimePicker by remember(goal.id) {
                    mutableStateOf(false)
                }

                val goalTime = goal.deadlineTime ?: LocalTime.of(12, 0)

                OutlinedButton(
                    onClick = {
                        if (goal.deadline != null) {
                            showGoalTimePicker = true
                        }
                    },
                    enabled = goal.deadline != null,
                    colors = if (SettingsProvider.wallpaperTheme == 4) {
                        ButtonDefaults.outlinedButtonColors(
                            containerColor = Color(0xFF29256E),
                            contentColor = Color(0xFFFFF8F0),
                            disabledContainerColor = Color(0x8829266E),
                            disabledContentColor = Color(0xFFCEC4E8)
                        )
                    } else {
                        ButtonDefaults.outlinedButtonColors()
                    }
                ) {
                    Text(
                        "Время: ${goalTime.format(timeFormatter)}"
                    )
                }

                if (showGoalTimePicker) {
                    ClockTimePicker(
                        initialTime = goalTime,
                        onDismiss = {
                            showGoalTimePicker = false
                        },
                        onConfirm = { selectedTime ->
                            val date = goal.deadline

                            if (date != null) {
                                val dateTime = date.atTime(selectedTime)

                                when {
                                    dateTime < LocalDateTime.now() -> {
                                        showMessage(
                                            "Нельзя выбрать время в прошлом"
                                        )
                                    }

                                    goal.tasks.any { task ->
                                        val taskDeadline = getDeadlineDateTime(
                                            task.deadline,
                                            task.deadlineTime
                                        )

                                        taskDeadline != null &&
                                                dateTime < taskDeadline
                                    } -> {
                                        showMessage(
                                            "Срок цели не может быть раньше срока задачи"
                                        )
                                    }

                                    else -> {
                                        updateGoal(
                                            goal.copy(
                                                deadlineTime = selectedTime
                                            )
                                        )
                                    }
                                }
                            }

                            showGoalTimePicker = false
                        }
                    )
                }
            }
            }
            if (showExitDialog) {
                ExitEditingDialog(
                    exitAfterDialog = exitAfterDialog,
                    onSave = {
                        // Сохраняем изменения независимо от того,
                        // какой кнопкой был открыт диалог.
                        currentTaskWindow = editedGoal
                        saveGoal(editedGoal, currentTaskWindowMode)
                        goalsRefreshKey++

                        originalGoal = editedGoal
                        isEditing = false
                        showExitDialog = false

                        val shouldExit = exitAfterDialog
                        exitAfterDialog = false

                        // При диалоге из «Назад» закрываем цель.
                        // При диалоге из «Отмена» остаёмся в цели.
                        if (shouldExit) {
                            onBack()
                        }
                    },
                    onDiscard = {
                        editedGoal = originalGoal
                        isEditing = false
                        showExitDialog = false

                        val shouldExit = exitAfterDialog
                        exitAfterDialog = false

                        // Отказ от изменений закрывает цель только тогда,
                        // когда диалог был вызван кнопкой «Назад».
                        if (shouldExit) {
                            onBack()
                        }
                    },
                    onContinueEditing = {
                        showExitDialog = false
                        exitAfterDialog = false
                    }
                )
            }
        }

        HorizontalDivider()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Задачи",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                "${goal.tasks.count { it.completed }}/${goal.tasks.size}",
                color = MaterialTheme.colorScheme.primary
            )
        }

        val animatedProgress by animateFloatAsState(
            targetValue = goal.progress.coerceIn(0f, 1f),
            animationSpec = tween(
                durationMillis = 700,
                easing = FastOutSlowInEasing
            ),
            label = "GoalProgressAnimation"
        )

        LinearProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        )

        Box(
            modifier = Modifier.weight(1f)
        ) {
            val scrollState = rememberLazyListState()

            LaunchedEffect(initialGoal.id, notificationTaskToEditId) {
                val taskId = notificationTaskToEditId
                if (taskId != null) {
                    val taskIndex = initialGoal.tasks.indexOfFirst { it.id == taskId }
                    if (taskIndex >= 0) {
                        isEditing = true
                        scrollState.animateScrollToItem(taskIndex)
                    }
                    if (notificationTaskToEditId == taskId) {
                        notificationTaskToEditId = null
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = 12.dp),
                state = scrollState,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (currentTaskWindowMode == 1) {
                    item(key = "springboard-task-folders") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Папки задач",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.weight(1f))
                                OutlinedButton(
                                    onClick = {
                                        editingTaskFolderId = null
                                        taskFolderName = ""
                                        showTaskFolderDialog = true
                                    },
                                    colors = if (SettingsProvider.wallpaperTheme == 4) {
                                        ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color(0xFF29256E),
                                            contentColor = Color(0xFFFFF8F0)
                                        )
                                    } else {
                                        ButtonDefaults.outlinedButtonColors()
                                    }
                                ) {
                                    Text("+ Новая папка")
                                }
                            }
                            taskFolders.chunked(4).forEach { folderRow ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    folderRow.forEach { folder ->
                                        UX.SpringBoardFolderTile(
                                            name = folder.name,
                                            itemCount = goal.tasks.count { it.folderId == folder.id },
                                            onOpen = { openedTaskFolderId = folder.id },
                                            onRename = {
                                                editingTaskFolderId = folder.id
                                                taskFolderName = folder.name
                                                showTaskFolderDialog = true
                                            },
                                            onDelete = {
                                                runCatching {
                                                    GoalsDatabase.deleteTaskFolder(folder.id, initialGoal.id)
                                                }.onSuccess {
                                                    val clearedGoal = goal.copy(
                                                        tasks = goal.tasks.map {
                                                            if (it.folderId == folder.id) it.copy(folderId = null) else it
                                                        }
                                                    )
                                                    editedGoal = clearedGoal
                                                    originalGoal = originalGoal.copy(
                                                        tasks = originalGoal.tasks.map {
                                                            if (it.folderId == folder.id) it.copy(folderId = null) else it
                                                        }
                                                    )
                                                    currentTaskWindow = clearedGoal
                                                    if (openedTaskFolderId == folder.id) openedTaskFolderId = null
                                                    goalsRefreshKey++
                                                }.onFailure {
                                                    showMessage(it.message ?: "Не удалось удалить папку")
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                items(
                    items = if (currentTaskWindowMode == 1) {
                        goal.tasks.filter { task ->
                            task.folderId == null || task.folderId !in taskFolders.map { it.id }.toSet()
                        }
                    } else goal.tasks,
                    key = { it.id }
                ) { task ->

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 2.dp,
                                color = getTaskBorderColor(task),
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                getTaskBorderColor(task).copy(alpha = 0.06f)
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = task.completed,
                                onCheckedChange = { checked ->
                                    val taskIndex =
                                        goal.tasks.indexOfFirst {
                                            it.id == task.id
                                        }

                                    // Нельзя выполнить задачу,
                                    // пока предыдущая не завершена.
                                    if (
                                        checked &&
                                        taskIndex > 0 &&
                                        !goal.tasks[taskIndex - 1].completed
                                    ) {
                                        showMessage(
                                            "Сначала выполните предыдущую задачу"
                                        )
                                        return@Checkbox
                                    }

                                    // Нельзя отменить задачу,
                                    // если уже выполнена следующая.
                                    if (
                                        !checked &&
                                        taskIndex < goal.tasks.size - 1 &&
                                        goal.tasks[taskIndex + 1].completed
                                    ) {
                                        showMessage(
                                            "Нельзя снять отметку с промежуточной задачи"
                                        )
                                        return@Checkbox
                                    }

                                    val updatedTasks = goal.tasks.map {
                                        if (it.id == task.id) {
                                            it.copy(
                                                completed = checked,
                                                completedAt = if (checked) LocalDateTime.now() else null
                                            )
                                        } else {
                                            it
                                        }
                                    }

                                    val allCompleted =
                                        updatedTasks.isNotEmpty() &&
                                                updatedTasks.all { it.completed }

                                    val anyCompleted =
                                        updatedTasks.any { it.completed }

                                    val newState = when {
                                        goal.state == GoalState.CANCELLED ->
                                            GoalState.CANCELLED

                                        allCompleted &&
                                                SettingsProvider.getProperty(
                                                    "auto_complete"
                                                ) != 0 ->
                                            GoalState.COMPLETED

                                        !anyCompleted &&
                                                goal.state != GoalState.NOT_STARTED ->
                                            GoalState.NOT_STARTED

                                        anyCompleted &&
                                                goal.state != GoalState.PAUSED ->
                                            GoalState.IN_PROGRESS

                                        else -> goal.state
                                    }

                                    val updatedGoal = goal.copy(
                                        tasks = updatedTasks,
                                        state = newState
                                    )

                                    if (currentTaskWindowMode == 1) {
                                        GoalsDatabase.updateTaskCompletion(
                                            initialGoal.id,
                                            task.id,
                                            checked,
                                            updatedTasks.first { it.id == task.id }.completedAt,
                                            newState,
                                            currentTaskWindowMode
                                        )
                                        editedGoal = updatedGoal
                                        currentTaskWindow = updatedGoal
                                    } else {
                                        updateGoal(updatedGoal)
                                    }

                                    if (
                                        allCompleted &&
                                        goal.state != GoalState.COMPLETED &&
                                        newState == GoalState.COMPLETED
                                    ) {
                                        showMessage(
                                            "Цель достигнута. Отличная работа!"
                                        )
                                    }

                                    goalsRefreshKey++
                                }
                            )

                            if (currentTaskWindowMode == 1 && taskFolders.isNotEmpty()) {
                                UX.FolderAssignmentMenu(
                                    currentFolderId = task.folderId,
                                    folders = taskFolderChoices,
                                    onMove = { folderId ->
                                        runCatching {
                                            if (!isEditing) {
                                                GoalsDatabase.moveTaskToFolder(
                                                    initialGoal.id,
                                                    task.id,
                                                    folderId
                                                )
                                            }
                                        }.onSuccess {
                                            val updatedGoal = editedGoal.copy(
                                                tasks = editedGoal.tasks.map {
                                                    if (it.id == task.id) it.copy(folderId = folderId) else it
                                                }
                                            )
                                            editedGoal = updatedGoal
                                            if (!isEditing) currentTaskWindow = updatedGoal
                                            goalsRefreshKey++
                                        }.onFailure {
                                            showMessage(it.message ?: "Не удалось переместить задачу")
                                        }
                                    }
                                )
                            }

                            if (isEditing) {
                                OutlinedTextField(
                                    value = task.title,
                                    onValueChange = { newTitle ->
                                        editedGoal = editedGoal.copy(
                                            tasks = editedGoal.tasks.map {
                                                if (it.id == task.id) {
                                                    it.copy(title = newTitle)
                                                } else {
                                                    it
                                                }
                                            }
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    label = {
                                        Text(
                                            "Задача",
                                            color = if (SettingsProvider.wallpaperTheme == 4) Color(0xFFFFF8F0) else Color.Unspecified
                                        )
                                    },
                                    colors = if (SettingsProvider.wallpaperTheme == 4) {
                                        OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color(0xFFFFF8F0),
                                        unfocusedTextColor = Color(0xFFFFF8F0),
                                        focusedLabelColor = Color(0xFFFFF8F0),
                                        unfocusedLabelColor = Color(0xFFE7DFFF),
                                        cursorColor = Color(0xFFFFF8F0),
                                        focusedBorderColor = Color(0xFFFFF8F0),
                                        unfocusedBorderColor = Color(0xFFD8CCFF),
                                        focusedContainerColor = Color(0xCC29256E),
                                        unfocusedContainerColor = Color(0xAA29256E)
                                    )
                                    } else {
                                        OutlinedTextFieldDefaults.colors()
                                    }
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Копирование задачи
                                    TextButton(
                                        onClick = {
                                            val nextId =
                                                (editedGoal.tasks.maxOfOrNull { it.id } ?: 0) + 1

                                            val taskIndex = editedGoal.tasks.indexOfFirst {
                                                it.id == task.id
                                            }

                                            val copiedTask = task.copy(
                                                id = nextId,
                                                completed = false,
                                                deadline = null,
                                                deadlineTime = null,
                                                completedAt = null
                                            )

                                            val updatedTasks = editedGoal.tasks.toMutableList().apply {
                                                add(taskIndex + 1, copiedTask)
                                            }

                                            editedGoal = editedGoal.copy(
                                                tasks = updatedTasks
                                            )
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = null
                                        )
                                    }

                                    // Удаление задачи
                                    TextButton(
                                        onClick = {
                                            editedGoal = editedGoal.copy(
                                                tasks = editedGoal.tasks.filterNot {
                                                    it.id == task.id
                                                }
                                            )
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = null
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = task.title,
                                    modifier = Modifier.weight(1f),
                                    fontSize = 15.sp,
                                    textDecoration = if (task.completed) {
                                        TextDecoration.LineThrough
                                    } else {
                                        TextDecoration.None
                                    },
                                    color = if (SettingsProvider.wallpaperTheme == 4) Color(0xFFFFF8F0) else mainWallpaperTextColor(SettingsProvider.wallpaperTheme)
                                        .copy(alpha = if (task.completed) 0.62f else 1f)
                                )

                                IconButton(
                                    onClick = {
                                        shareTaskWithWindows(goal, task)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = "Поделиться задачей"
                                    )
                                }
                            }
                        }

                        // Описание задачи
                        if (isEditing) {
                            val taskDescriptionScrollState = rememberScrollState()

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 56.dp)
                                    .heightIn(max = 140.dp)
                            ) {
                                OutlinedTextField(
                                    value = task.description,
                                    onValueChange = { newDescription ->
                                        editedGoal = editedGoal.copy(
                                            tasks = editedGoal.tasks.map {
                                                if (it.id == task.id) {
                                                    it.copy(description = newDescription)
                                                } else {
                                                    it
                                                }
                                            }
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp),
                                    label = {
                                        Text(
                                            "Описание задачи",
                                            color = if (SettingsProvider.wallpaperTheme == 4) Color(0xFFFFF8F0) else Color.Unspecified
                                        )
                                    },
                                    minLines = 2,
                                    maxLines = 5,
                                    colors = if (SettingsProvider.wallpaperTheme == 4) {
                                        OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color(0xFFFFF8F0),
                                        unfocusedTextColor = Color(0xFFFFF8F0),
                                        focusedLabelColor = Color(0xFFFFF8F0),
                                        unfocusedLabelColor = Color(0xFFE7DFFF),
                                        cursorColor = Color(0xFFFFF8F0),
                                        focusedBorderColor = Color(0xFFFFF8F0),
                                        unfocusedBorderColor = Color(0xFFD8CCFF),
                                        focusedContainerColor = Color(0xCC29256E),
                                        unfocusedContainerColor = Color(0xAA29256E)
                                    )
                                    } else {
                                        OutlinedTextFieldDefaults.colors()
                                    }
                                )
                            }
                        } else if (task.description.isNotBlank()) {
                            val taskDescriptionScrollState = rememberScrollState()

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 56.dp)
                                    .heightIn(max = 100.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .verticalScroll(taskDescriptionScrollState)
                                        .padding(end = 8.dp)
                                ) {
                                    Text(
                                        text = task.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (SettingsProvider.wallpaperTheme == 4) Color(0xFFE7DFFF) else mainWallpaperSecondaryTextColor(SettingsProvider.wallpaperTheme)
                                    )
                                }

                                VerticalScrollbar(
                                    adapter = rememberScrollbarAdapter(taskDescriptionScrollState),
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .width(8.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 56.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Срок задачи:",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (SettingsProvider.wallpaperTheme == 4) Color(0xFFFFF8F0) else Color.Unspecified
                            )
                        }

                        if (isEditing) {
                            Column {
                                GoalDatePicker(
                                    deadline = task.deadline,
                                    onDateSelected = { date ->
                                        val taskIndex =
                                            editedGoal.tasks.indexOfFirst {
                                                it.id == task.id
                                            }

                                        val time = task.deadlineTime
                                            ?: LocalTime.of(12, 0)

                                        val dateTime = date.atTime(time)

                                        val previousDeadline =
                                            editedGoal.tasks
                                                .getOrNull(taskIndex - 1)
                                                ?.let {
                                                    getDeadlineDateTime(
                                                        it.deadline,
                                                        it.deadlineTime
                                                    )
                                                }

                                        val nextDeadline =
                                            editedGoal.tasks
                                                .getOrNull(taskIndex + 1)
                                                ?.let {
                                                    getDeadlineDateTime(
                                                        it.deadline,
                                                        it.deadlineTime
                                                    )
                                                }

                                        val goalDeadline =
                                            getDeadlineDateTime(
                                                editedGoal.deadline,
                                                editedGoal.deadlineTime
                                            )

                                        when {
                                            dateTime < LocalDateTime.now() -> {
                                                showMessage(
                                                    "Нельзя выбрать дату и время в прошлом"
                                                )
                                                false
                                            }

                                            goalDeadline != null &&
                                                    dateTime > goalDeadline -> {
                                                showMessage(
                                                    "Срок задачи не может превышать срок цели"
                                                )
                                                false
                                            }

                                            previousDeadline != null &&
                                                    dateTime <= previousDeadline -> {
                                                showMessage(
                                                    "Срок задачи должен быть позже предыдущей"
                                                )
                                                false
                                            }

                                            nextDeadline != null &&
                                                    dateTime >= nextDeadline -> {
                                                showMessage(
                                                    "Срок задачи должен быть раньше следующей"
                                                )
                                                false
                                            }

                                            else -> {
                                                editedGoal = editedGoal.copy(
                                                    tasks = editedGoal.tasks.map {
                                                        if (it.id == task.id) {
                                                            it.copy(
                                                                deadline = date,
                                                                deadlineTime = time
                                                            )
                                                        } else {
                                                            it
                                                        }
                                                    }
                                                )
                                                true
                                            }
                                        }
                                    }
                                )

                                var showTaskTimePicker by remember(task.id) {
                                    mutableStateOf(false)
                                }

                                val currentTask = editedGoal.tasks.find {
                                    it.id == task.id
                                }

                                val taskTime = currentTask?.deadlineTime
                                    ?: LocalTime.of(12, 0)

                                OutlinedButton(
                                    onClick = {
                                        if (currentTask?.deadline != null) {
                                            showTaskTimePicker = true
                                        }
                                    },
                                    enabled = currentTask?.deadline != null,
                                    colors = if (SettingsProvider.wallpaperTheme == 4) {
                                        ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color(0xFF29256E),
                                            contentColor = Color(0xFFFFF8F0),
                                            disabledContainerColor = Color(0x8829266E),
                                            disabledContentColor = Color(0xFFCEC4E8)
                                        )
                                    } else {
                                        ButtonDefaults.outlinedButtonColors()
                                    }
                                ) {
                                    Text(
                                        "Время: ${taskTime.format(timeFormatter)}"
                                    )
                                }

                                if (showTaskTimePicker) {
                                    ClockTimePicker(
                                        initialTime = taskTime,
                                        onDismiss = {
                                            showTaskTimePicker = false
                                        },
                                        onConfirm = { selectedTime ->
                                            val currentDeadline = editedGoal.tasks.find {
                                                it.id == task.id
                                            }?.deadline

                                            if (currentDeadline != null) {
                                                val dateTime = currentDeadline.atTime(selectedTime)

                                                val taskIndex = editedGoal.tasks.indexOfFirst {
                                                    it.id == task.id
                                                }

                                                val previousDeadline = editedGoal.tasks
                                                    .getOrNull(taskIndex - 1)
                                                    ?.let {
                                                        getDeadlineDateTime(
                                                            it.deadline,
                                                            it.deadlineTime
                                                        )
                                                    }

                                                val nextDeadline = editedGoal.tasks
                                                    .getOrNull(taskIndex + 1)
                                                    ?.let {
                                                        getDeadlineDateTime(
                                                            it.deadline,
                                                            it.deadlineTime
                                                        )
                                                    }

                                                val goalDeadline = getDeadlineDateTime(
                                                    editedGoal.deadline,
                                                    editedGoal.deadlineTime
                                                )

                                                when {
                                                    dateTime < LocalDateTime.now() -> {
                                                        showMessage(
                                                            "Нельзя выбрать время в прошлом"
                                                        )
                                                    }

                                                    goalDeadline != null &&
                                                            dateTime > goalDeadline -> {
                                                        showMessage(
                                                            "Срок задачи не может превышать срок цели"
                                                        )
                                                    }

                                                    previousDeadline != null &&
                                                            dateTime <= previousDeadline -> {
                                                        showMessage(
                                                            "Срок задачи должен быть позже предыдущей"
                                                        )
                                                    }

                                                    nextDeadline != null &&
                                                            dateTime >= nextDeadline -> {
                                                        showMessage(
                                                            "Срок задачи должен быть раньше следующей"
                                                        )
                                                    }

                                                    else -> {
                                                        editedGoal = editedGoal.copy(
                                                            tasks = editedGoal.tasks.map {
                                                                if (it.id == task.id) {
                                                                    it.copy(
                                                                        deadlineTime = selectedTime
                                                                    )
                                                                } else {
                                                                    it
                                                                }
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            showTaskTimePicker = false
                                        }
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = task.deadline?.let { date ->
                                    "$date ${
                                        task.deadlineTime?.format(
                                            timeFormatter
                                        ) ?: "12:00"
                                    }"
                                } ?: "Не установлен",
                                modifier = Modifier.padding(start = 56.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (SettingsProvider.wallpaperTheme == 4) Color(0xFFE7DFFF) else mainWallpaperSecondaryTextColor(SettingsProvider.wallpaperTheme)
                            )
                        }
                    }
                }
            }

            VerticalScrollbar(
                adapter = rememberScrollbarAdapter(scrollState),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
            )
        }

        if (isEditing) {
            OutlinedButton(
                onClick = {
                    val nextId =
                        (goal.tasks.maxOfOrNull { it.id } ?: 0) + 1

                    editedGoal = editedGoal.copy(
                        tasks = editedGoal.tasks + GoalTask(
                            id = nextId,
                            title = "",
                            description = "",
                            completed = false,
                            deadline = null,
                            deadlineTime = null
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                colors = if (SettingsProvider.wallpaperTheme == 4) {
                    ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF29256E),
                        contentColor = Color(0xFFFFF8F0)
                    )
                } else {
                    ButtonDefaults.outlinedButtonColors()
                }
            ) {
                Text("+ Добавить задачу")
            }

            androidx.compose.material3.Button(
                onClick = {
                    currentTaskWindow = editedGoal

                    saveGoal(
                        editedGoal,
                        currentTaskWindowMode
                    )

                    goalsRefreshKey++
                    originalGoal = editedGoal
                    isEditing = false
                    exitAfterDialog = false
                },
                enabled = goal.title.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Сохранить изменения")
            }
        }
    }
    }
}

fun addTaskAcctivity() {
    showAddGoalDialog = true
}

@Composable
fun DeleteConfirmationDialog() {
    val deleteAction: () -> Unit = {
        deleteGoalConfirmed(pendingDeleteGoalId, 3)
        showDeleteConfirmation = false
        pendingDeleteGoalId = -1
        goalsRefreshKey++
    }

    if (showDeleteConfirmation) {
        if (SettingsProvider.getProperty("confirm_delete") != 0) {
            AlertDialog(
                onDismissRequest = {
                    showDeleteConfirmation = false
                },
                title = {
                    Text("Удаление цели")
                },
                text = {
                    Text(
                        "Удалить цель без возможности восстановления?"
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            deleteAction()
                        }
                    ) {
                        Text("Удалить")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showDeleteConfirmation = false
                            pendingDeleteGoalId = -1
                        }
                    ) {
                        Text("Отмена")
                    }
                }
            )
        } else {
            deleteAction()
        }
    }
}

@Composable
fun EmptyTrashConfirmationDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    if (show) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text("Очистка корзины")
            },
            text = {
                Text(
                    "Удалить все цели из корзины без возможности восстановления?"
                )
            },
            confirmButton = {
                TextButton(onClick = onConfirm) {
                    Text("Очистить")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text("Отмена")
                }
            }
        )
    }
}

fun getTaskBorderColor(task: GoalTask): Color {
    if (task.completed || task.deadline == null) {
        return Color.Transparent
    }

    val deadlineDateTime = getDeadlineDateTime(
        task.deadline,
        task.deadlineTime
    ) ?: return Color.Transparent

    val daysLeft = ChronoUnit.DAYS.between(
        LocalDate.now(),
        task.deadline
    )

    val cyanINT = SettingsProvider.getProperty("cyan_int")

    return when {
        deadlineDateTime < LocalDateTime.now() ->
            Color.Red

        cyanINT == null ->
            Color.Transparent

        daysLeft <= cyanINT ->
            Color.Cyan

        else ->
            Color.Transparent
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClockTimePicker(
    initialTime: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = true
    )

    Dialog(
        onDismissRequest = onDismiss
    ) {
        androidx.compose.material3.Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Выберите время",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                TimePicker(
                    state = timePickerState
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss
                    ) {
                        Text("Отмена")
                    }

                    TextButton(
                        onClick = {
                            onConfirm(
                                LocalTime.of(
                                    timePickerState.hour,
                                    timePickerState.minute
                                )
                            )
                        }
                    ) {
                        Text("Подтвердить")
                    }
                }
            }
        }
    }
}
@Composable
fun ExitEditingDialog(
    exitAfterDialog: Boolean,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    onContinueEditing: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onContinueEditing,
        title = {
            Text("Несохранённые изменения")
        },
        text = {
            Text(
                if (exitAfterDialog) {
                    "Вы изменили цель. Сохранить изменения перед выходом?"
                } else {
                    "Вы изменили цель. Сохранить изменения перед отменой редактирования?"
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onSave) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDiscard) {
                    Text("Не сохранять")
                }
                TextButton(onClick = onContinueEditing) {
                    Text("Продолжить")
                }
            }
        }
    )
}
