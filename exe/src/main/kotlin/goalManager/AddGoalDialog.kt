
package com.windows.splanner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private fun deadlineDateTime(
    date: LocalDate?,
    time: LocalTime?
): LocalDateTime? = date?.atTime(time ?: LocalTime.NOON)

private fun defaultTimeForDate(
    date: LocalDate,
    preferredTime: LocalTime?
): LocalTime {
    val now = LocalDateTime.now()
    val time = preferredTime ?: LocalTime.NOON

    return if (
        date == now.toLocalDate() &&
        !date.atTime(time).isAfter(now)
    ) {
        now.plusMinutes(1).withSecond(0).withNano(0).toLocalTime()
    } else {
        time
    }
}

@Composable
fun AddGoalDialog(
    onDismiss: () -> Unit,
    dialogTitle: String = "Новая цель",
    onCreate: ((Goal) -> Unit)? = null
) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf<LocalDate?>(null) }
    var deadlineTime by remember { mutableStateOf<LocalTime?>(null) }

    val tasks = remember {
        mutableStateListOf<GoalTask>()
    }

    var newTask by remember { mutableStateOf("") }
    var newTaskDescription by remember { mutableStateOf("") }
    var newTaskDeadline by remember { mutableStateOf<LocalDate?>(null) }
    var newTaskDeadlineTime by remember { mutableStateOf<LocalTime?>(null) }
    var showNewTaskTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,

        title = {
            Text(dialogTitle)
        },

        text = {
            Column(
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .heightIn(max = 550.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название цели") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Описание") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )

                Text("Срок выполнения цели")

                GoalDatePicker(
                    deadline = deadline,
                    onDateSelected = { date ->
                        val selectedDeadlineTime =
                            defaultTimeForDate(date, deadlineTime)
                        val selectedDeadline =
                            date.atTime(selectedDeadlineTime)

                        when {
                            selectedDeadline.isBefore(LocalDateTime.now()) -> {
                                showMessage("Нельзя выбрать дату и время в прошлом")
                                false
                            }

                            tasks.any {
                                deadlineDateTime(it.deadline, it.deadlineTime)
                                    ?.isAfter(selectedDeadline) == true
                            } -> {
                                showMessage(
                                    "Срок цели не может быть раньше срока задачи"
                                )
                                false
                            }

                            else -> {
                                deadline = date
                                deadlineTime = selectedDeadlineTime
                                true
                            }
                        }
                    }
                )

                var showGoalTimePicker by remember(deadline) {
                    mutableStateOf(false)
                }

                OutlinedButton(
                    onClick = { showGoalTimePicker = true },
                    enabled = deadline != null
                ) {
                    Text(
                        "Время: ${(deadlineTime ?: LocalTime.NOON)}"
                    )
                }

                if (showGoalTimePicker) {
                    ClockTimePicker(
                        initialTime = deadlineTime ?: LocalTime.NOON,
                        onDismiss = { showGoalTimePicker = false },
                        onConfirm = { selectedTime ->
                            val selectedDeadline =
                                deadline?.atTime(selectedTime)

                            when {
                                selectedDeadline != null &&
                                        selectedDeadline.isBefore(LocalDateTime.now()) -> {
                                    showMessage("Нельзя выбрать дату и время в прошлом")
                                }

                                selectedDeadline != null && tasks.any {
                                    deadlineDateTime(it.deadline, it.deadlineTime)
                                        ?.isAfter(selectedDeadline) == true
                                } -> {
                                    showMessage(
                                        "Срок цели не может быть раньше срока задачи"
                                    )
                                }

                                else -> deadlineTime = selectedTime
                            }
                            showGoalTimePicker = false
                        }
                    )
                }

                HorizontalDivider()

                Text(
                    text = "Задачи",
                    style = MaterialTheme.typography.headlineLarge
                )

                tasks.forEachIndexed { index, task ->

                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = task.title,
                                onValueChange = {
                                    tasks[index] = task.copy(title = it)
                                },
                                modifier = Modifier.weight(1f),
                                label = {
                                    Text("Задача ${index + 1}")
                                }
                            )

                            TextButton(
                                onClick = {
                                    tasks.removeAt(index)
                                }
                            ) {
                                Text("✕")
                            }
                        }

                        OutlinedTextField(
                            value = task.description,
                            onValueChange = {
                                tasks[index] = task.copy(description = it)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            label = {
                                Text("Описание задачи")
                            },
                            minLines = 2,
                            maxLines = 5
                        )

                        Text("Срок задачи")

                        GoalDatePicker(
                            deadline = task.deadline,
                            onDateSelected = { date ->
                                val selectedTime =
                                    defaultTimeForDate(date, task.deadlineTime)
                                val selectedDeadline =
                                    date.atTime(selectedTime)
                                val previousDeadline = tasks.getOrNull(index - 1)
                                    ?.let {
                                        deadlineDateTime(it.deadline, it.deadlineTime)
                                    }
                                val nextDeadline = tasks.getOrNull(index + 1)
                                    ?.let {
                                        deadlineDateTime(it.deadline, it.deadlineTime)
                                    }
                                val goalDeadline =
                                    deadlineDateTime(deadline, deadlineTime)

                                when {
                                    selectedDeadline.isBefore(LocalDateTime.now()) -> {
                                        showMessage(
                                            "Нельзя выбрать дату и время в прошлом"
                                        )
                                        false
                                    }

                                    goalDeadline != null &&
                                            selectedDeadline.isAfter(goalDeadline) -> {
                                        showMessage(
                                            "Срок задачи не может превышать срок цели"
                                        )
                                        false
                                    }

                                    previousDeadline != null &&
                                            !selectedDeadline.isAfter(previousDeadline) -> {
                                        showMessage(
                                            "Срок задачи должен быть позже предыдущей задачи"
                                        )
                                        false
                                    }

                                    nextDeadline != null &&
                                            !selectedDeadline.isBefore(nextDeadline) -> {
                                        showMessage(
                                            "Срок задачи должен быть раньше следующей задачи"
                                        )
                                        false
                                    }

                                    else -> {
                                        tasks[index] =
                                            tasks[index].copy(
                                                deadline = date,
                                                deadlineTime = selectedTime
                                            )
                                        true
                                    }
                                }
                            }
                        )

                        var showTaskTimePicker by remember(task.id) {
                            mutableStateOf(false)
                        }

                        OutlinedButton(
                            onClick = { showTaskTimePicker = true },
                            enabled = task.deadline != null
                        ) {
                            Text("Время: ${task.deadlineTime ?: LocalTime.NOON}")
                        }

                        if (showTaskTimePicker) {
                            ClockTimePicker(
                                initialTime = task.deadlineTime ?: LocalTime.NOON,
                                onDismiss = { showTaskTimePicker = false },
                                onConfirm = { selectedTime ->
                                    val selectedDeadline =
                                        task.deadline?.atTime(selectedTime)
                                    val previousDeadline =
                                        tasks.getOrNull(index - 1)?.let {
                                            deadlineDateTime(
                                                it.deadline,
                                                it.deadlineTime
                                            )
                                        }
                                    val nextDeadline =
                                        tasks.getOrNull(index + 1)?.let {
                                            deadlineDateTime(
                                                it.deadline,
                                                it.deadlineTime
                                            )
                                        }
                                    val goalDeadline =
                                        deadlineDateTime(deadline, deadlineTime)

                                    when {
                                        selectedDeadline != null &&
                                                selectedDeadline.isBefore(LocalDateTime.now()) -> {
                                            showMessage(
                                                "Нельзя выбрать дату и время в прошлом"
                                            )
                                        }

                                        selectedDeadline != null &&
                                                goalDeadline != null &&
                                                selectedDeadline.isAfter(goalDeadline) -> {
                                            showMessage(
                                                "Срок задачи не может превышать срок цели"
                                            )
                                        }

                                        selectedDeadline != null &&
                                                previousDeadline != null &&
                                                !selectedDeadline.isAfter(previousDeadline) -> {
                                            showMessage(
                                                "Срок задачи должен быть позже предыдущей задачи"
                                            )
                                        }

                                        selectedDeadline != null &&
                                                nextDeadline != null &&
                                                !selectedDeadline.isBefore(nextDeadline) -> {
                                            showMessage(
                                                "Срок задачи должен быть раньше следующей задачи"
                                            )
                                        }

                                        else -> tasks[index] =
                                            task.copy(deadlineTime = selectedTime)
                                    }
                                    showTaskTimePicker = false
                                }
                            )
                        }
                    }
                }

                HorizontalDivider()

                Text("Новая задача")

                OutlinedTextField(
                    value = newTask,
                    onValueChange = { newTask = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Название задачи")
                    },
                    singleLine = true
                )

                OutlinedTextField(
                    value = newTaskDescription,
                    onValueChange = {
                        newTaskDescription = it
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text("Описание задачи")
                    },
                    minLines = 2,
                    maxLines = 5
                )

                Text("Срок задачи")

                GoalDatePicker(
                    deadline = newTaskDeadline,
                    onDateSelected = { date ->
                        val selectedTime =
                            defaultTimeForDate(date, newTaskDeadlineTime)
                        val selectedDeadline =
                            date.atTime(selectedTime)
                        val previousDeadline = tasks.lastOrNull()?.let {
                            deadlineDateTime(it.deadline, it.deadlineTime)
                        }
                        val goalDeadline =
                            deadlineDateTime(deadline, deadlineTime)

                        when {
                            selectedDeadline.isBefore(LocalDateTime.now()) -> {
                                showMessage(
                                    "Нельзя выбрать дату и время в прошлом"
                                )
                                false
                            }

                            goalDeadline != null &&
                                    selectedDeadline.isAfter(goalDeadline) -> {
                                showMessage(
                                    "Срок задачи не может превышать срок цели"
                                )
                                false
                            }

                            previousDeadline != null &&
                                    !selectedDeadline.isAfter(previousDeadline) -> {
                                showMessage(
                                    "Срок новой задачи должен быть позже предыдущей"
                                )
                                false
                            }

                            else -> {
                                newTaskDeadline = date
                                newTaskDeadlineTime = selectedTime
                                true
                            }
                        }
                    }
                )

                OutlinedButton(
                    onClick = { showNewTaskTimePicker = true },
                    enabled = newTaskDeadline != null
                ) {
                    Text(
                        "Время: ${newTaskDeadlineTime ?: LocalTime.NOON}"
                    )
                }

                if (showNewTaskTimePicker) {
                    ClockTimePicker(
                        initialTime = newTaskDeadlineTime ?: LocalTime.NOON,
                        onDismiss = { showNewTaskTimePicker = false },
                        onConfirm = { selectedTime ->
                            val selectedDeadline =
                                newTaskDeadline?.atTime(selectedTime)
                            val previousDeadline = tasks.lastOrNull()?.let {
                                deadlineDateTime(it.deadline, it.deadlineTime)
                            }
                            val goalDeadline =
                                deadlineDateTime(deadline, deadlineTime)

                            when {
                                selectedDeadline != null &&
                                        selectedDeadline.isBefore(LocalDateTime.now()) -> {
                                    showMessage(
                                        "Нельзя выбрать дату и время в прошлом"
                                    )
                                }

                                selectedDeadline != null &&
                                        goalDeadline != null &&
                                        selectedDeadline.isAfter(goalDeadline) -> {
                                    showMessage(
                                        "Срок задачи не может превышать срок цели"
                                    )
                                }

                                selectedDeadline != null &&
                                        previousDeadline != null &&
                                        !selectedDeadline.isAfter(previousDeadline) -> {
                                    showMessage(
                                        "Срок новой задачи должен быть позже предыдущей"
                                    )
                                }

                                else -> newTaskDeadlineTime = selectedTime
                            }
                            showNewTaskTimePicker = false
                        }
                    )
                }

                TextButton(
                    onClick = {
                        if (newTask.isNotBlank()) {
                            tasks.add(
                                GoalTask(
                                    id = (tasks.maxOfOrNull { it.id } ?: 0) + 1,
                                    title = newTask.trim(),
                                    description = newTaskDescription.trim(),
                                    completed = false,
                                    deadline = newTaskDeadline,
                                    deadlineTime = newTaskDeadlineTime
                                )
                            )

                            newTask = ""
                            newTaskDeadline = null
                            newTaskDeadlineTime = null
                            newTaskDescription = ""
                        }
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("+ Добавить задачу")
                }
            }
        },

        confirmButton = {
            Button(
                onClick = {
                    val allGoals =
                        GoalStorage.load() +
                                GoalArchiveStorage.load() +
                                GoalTrashedStorage.load()

                    val newId =
                        (allGoals.maxOfOrNull { it.id } ?: 0) + 1

                    val goal = Goal(
                        id = newId,
                        title = title.trim(),
                        description = description.trim(),
                        deadline = deadline,
                        deadlineTime = deadlineTime,
                        tasks = tasks.toList()
                    )

                    if (onCreate != null) {
                        onCreate(goal)
                    } else {
                        GoalStorage.save(GoalStorage.load() + goal)
                        goalsRefreshKey++
                        showMessage("Задача создана")
                    }
                    onDismiss()
                },
                enabled = title.isNotBlank()
            ) {
                Text("Создать")
            }
        },

        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}
