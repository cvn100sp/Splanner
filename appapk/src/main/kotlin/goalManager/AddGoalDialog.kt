
package com.windows.splanner

import android.widget.Toast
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
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
fun AddGoalDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var deadline by remember { mutableStateOf<LocalDate?>(null) }

    val tasks = remember {
        mutableStateListOf<GoalTask>()
    }

    var newTask by remember { mutableStateOf("") }
    var newTaskDescription by remember { mutableStateOf("") }
    var newTaskDeadline by remember { mutableStateOf<LocalDate?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,

        title = {
            Text("Новая цель")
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
                        when {
                            date.isBefore(LocalDate.now()) -> {
                                Toast.makeText(
                                    context,
                                    "Нельзя выбрать дату в прошлом",
                                    Toast.LENGTH_SHORT
                                ).show()
                                false
                            }

                            tasks.any { it.deadline?.isAfter(date) == true } -> {
                                Toast.makeText(
                                    context,
                                    "Срок цели не может быть раньше срока задачи",
                                    Toast.LENGTH_LONG
                                ).show()
                                false
                            }

                            else -> {
                                deadline = date
                                true
                            }
                        }
                    }
                )

                Divider()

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
                                label = { Text("Задача ${index + 1}") }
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
                            label = { Text("Описание задачи") },
                            minLines = 2,
                            maxLines = 5
                        )

                        Text("Срок задачи")

                        GoalDatePicker(
                            deadline = task.deadline,
                            onDateSelected = { date ->
                                val previousDeadline =
                                    tasks.getOrNull(index - 1)?.deadline

                                val nextDeadline =
                                    tasks.getOrNull(index + 1)?.deadline

                                when {
                                    date.isBefore(LocalDate.now()) -> {
                                        Toast.makeText(
                                            context,
                                            "Нельзя выбрать дату в прошлом",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                        false
                                    }

                                    deadline != null && date.isAfter(deadline) -> {
                                        Toast.makeText(
                                            context,
                                            "Срок задачи не может превышать срок цели",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        false
                                    }

                                    previousDeadline != null && !date.isAfter(previousDeadline) -> {
                                        Toast.makeText(
                                            context,
                                            "Срок задачи должен быть позже предыдущей задачи",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        false
                                    }

                                    nextDeadline != null && !date.isBefore(nextDeadline) -> {
                                        Toast.makeText(
                                            context,
                                            "Срок задачи должен быть раньше следующей задачи",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        false
                                    }

                                    else -> {
                                        tasks[index] = tasks[index].copy(deadline = date)
                                        true
                                    }
                                }
                            }
                        )
                    }
                }

                Divider()

                Text("Новая задача")

                OutlinedTextField(
                    value = newTask,
                    onValueChange = { newTask = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Название задачи") },
                    singleLine = true
                )

                OutlinedTextField(
                    value = newTaskDescription,
                    onValueChange = { newTaskDescription = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Описание задачи") },
                    minLines = 2,
                    maxLines = 5
                )

                Text("Срок задачи")

                GoalDatePicker(
                    deadline = newTaskDeadline,
                    onDateSelected = { date ->
                        val previousDeadline = tasks.lastOrNull()?.deadline

                        when {
                            date.isBefore(LocalDate.now()) -> {
                                Toast.makeText(
                                    context,
                                    "Нельзя выбрать дату в прошлом",
                                    Toast.LENGTH_SHORT
                                ).show()
                                false
                            }

                            deadline != null && date.isAfter(deadline) -> {
                                Toast.makeText(
                                    context,
                                    "Срок задачи не может превышать срок цели",
                                    Toast.LENGTH_LONG
                                ).show()
                                false
                            }

                            previousDeadline != null && !date.isAfter(previousDeadline) -> {
                                Toast.makeText(
                                    context,
                                    "Срок новой задачи должен быть позже предыдущей",
                                    Toast.LENGTH_LONG
                                ).show()
                                false
                            }

                            else -> {
                                newTaskDeadline = date
                                true
                            }
                        }
                    }
                )

                TextButton(
                    onClick = {
                        if (newTask.isNotBlank()) {
                            tasks.add(
                                GoalTask(
                                    id = (tasks.maxOfOrNull { it.id } ?: 0) + 1,
                                    title = newTask.trim(),
                                    description = newTaskDescription.trim(),
                                    completed = false,
                                    deadline = newTaskDeadline
                                )
                            )

                            newTask = ""
                            newTaskDeadline = null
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
                        tasks = tasks.toList()
                    )

                    GoalStorage.save(
                        GoalStorage.load() + goal
                    )

                    goalsRefreshKey++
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
