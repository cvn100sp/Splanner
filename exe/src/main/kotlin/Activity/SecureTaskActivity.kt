
package com.windows.splanner

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val secureTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm")

private fun secureGetDeadlineDateTime(
    date: LocalDate?,
    time: LocalTime?
): LocalDateTime? = date?.atTime(time ?: LocalTime.of(12, 0))

@Composable
fun secure_task_foreground_window(
    initialGoal: Goal,
    categoryId: Int?,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {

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
            SecureGoalStorage.save(updated, categoryId)
            onSaved()
        }
    }

    val goal = editedGoal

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

    val wallpaperTextColor = when (SettingsProvider.wallpaperTheme) {
        1 -> Color(0xFFF7F4FF)
        2 -> Color(0xFF59300F)
        3 -> Color(0xFF21102B)
        4 -> Color(0xFF29256E)
        else -> Color(0xFF29256E)
    }

    CompositionLocalProvider(LocalContentColor provides wallpaperTextColor) {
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
                    onClick = {
                        originalGoal = editedGoal
                        editedGoal = originalGoal
                        isEditing = true
                    },
                    colors = if (SettingsProvider.wallpaperTheme == 4) {
                        ButtonDefaults.textButtonColors(
                            containerColor = Color(0xFF29256E),
                            contentColor = Color(0xFFFFF8F0)
                        )
                    } else {
                        ButtonDefaults.textButtonColors()
                    },
                    shape = RoundedCornerShape(22.dp)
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
                onClick = {
                    if (isEditing && hasChanges) {
                        // Диалог открыт кнопкой «Назад»:
                        // после сохранения или отказа закрываем цель.
                        exitAfterDialog = true
                        showExitDialog = true
                    } else {
                        onBack()
                    }
                },
                colors = if (SettingsProvider.wallpaperTheme == 4) {
                    ButtonDefaults.textButtonColors(
                        containerColor = Color(0xFF29256E),
                        contentColor = Color(0xFFFFF8F0)
                    )
                } else {
                    ButtonDefaults.textButtonColors()
                },
                shape = RoundedCornerShape(22.dp)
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
                        color = MaterialTheme.colorScheme.primary,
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
                LocalContentColor provides if (SettingsProvider.wallpaperTheme == 4) Color(0xFFFFF8F0) else wallpaperTextColor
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
                                val taskDeadline = secureGetDeadlineDateTime(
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
                    enabled = goal.deadline != null
                ) {
                    Text(
                        "Время: ${goalTime.format(secureTimeFormatter)}"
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
                                        val taskDeadline = secureGetDeadlineDateTime(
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
                        SecureGoalStorage.save(editedGoal, categoryId)
                        onSaved()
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

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(end = 12.dp),
                state = scrollState,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = goal.tasks,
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
                                            it.copy(completed = checked)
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
                                                goal.state == GoalState.NOT_STARTED ->
                                            GoalState.IN_PROGRESS

                                        else -> goal.state
                                    }

                                    val updatedGoal = goal.copy(
                                        tasks = updatedTasks,
                                        state = newState
                                    )

                                    updateGoal(updatedGoal)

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
                                                completed = false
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
                                    color = if (SettingsProvider.wallpaperTheme == 4) {
                                        Color(0xFFFFF8F0)
                                    } else if (task.completed) {
                                        if (SettingsProvider.wallpaperTheme == 3) wallpaperTextColor else wallpaperTextColor.copy(alpha = 0.9f)
                                    } else {
                                        wallpaperTextColor
                                    }
                                )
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
                                        color = if (SettingsProvider.wallpaperTheme == 4) {
                                    Color(0xFFFFF8F0)
                                } else if (SettingsProvider.wallpaperTheme == 3) {
                                    wallpaperTextColor
                                } else {
                                    wallpaperTextColor.copy(alpha = 0.9f)
                                }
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
                                                    secureGetDeadlineDateTime(
                                                        it.deadline,
                                                        it.deadlineTime
                                                    )
                                                }

                                        val nextDeadline =
                                            editedGoal.tasks
                                                .getOrNull(taskIndex + 1)
                                                ?.let {
                                                    secureGetDeadlineDateTime(
                                                        it.deadline,
                                                        it.deadlineTime
                                                    )
                                                }

                                        val goalDeadline =
                                            secureGetDeadlineDateTime(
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
                                        "Время: ${taskTime.format(secureTimeFormatter)}"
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
                                                        secureGetDeadlineDateTime(
                                                            it.deadline,
                                                            it.deadlineTime
                                                        )
                                                    }

                                                val nextDeadline = editedGoal.tasks
                                                    .getOrNull(taskIndex + 1)
                                                    ?.let {
                                                        secureGetDeadlineDateTime(
                                                            it.deadline,
                                                            it.deadlineTime
                                                        )
                                                    }

                                                val goalDeadline = secureGetDeadlineDateTime(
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
                                            secureTimeFormatter
                                        ) ?: "12:00"
                                    }"
                                } ?: "Не установлен",
                                modifier = Modifier.padding(start = 56.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (SettingsProvider.wallpaperTheme == 3) wallpaperTextColor else wallpaperTextColor.copy(alpha = 0.9f)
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
                    SecureGoalStorage.save(editedGoal, categoryId)
                    onSaved()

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

