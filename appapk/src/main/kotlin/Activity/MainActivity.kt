
package com.windows.splanner

import android.os.Build
import android.os.Bundle
import android.os.PersistableBundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Addchart
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.checkerframework.checker.units.qual.Length
import java.time.LocalDate

private var currentTaskWindow: Goal? by mutableStateOf(null)
private var currentSelection by mutableStateOf(1)
private var currentTaskWindowMode by mutableStateOf(1)

lateinit private var context: android.content.Context
class MainActivity: ComponentActivity() { // id=1
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        context = this
        setContent {
            var wallpaper by remember {
                mutableStateOf(SettingsProvider.getProperty("wallpaper"))
            }
            UX.setWallpaper(when(wallpaper){
                2->R.drawable.theme_2
                3->R.drawable.theme_3
                4->R.drawable.theme_4
                else->R.drawable.theme_1
            })
            Row(
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(UX.MenuDpVal)
                        .background(Color.LightGray),
                    contentAlignment = Alignment.TopStart
                ) {
                    Column(
                        modifier = Modifier.fillMaxHeight(),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.Top
                    ) {
                        Text(
                            text = "Меню",
                            fontSize = 24.sp,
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
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.TopStart
                ) {
                    when {
                        currentSelection >= 1 -> {
                            Box(
                                modifier = Modifier
                                    .height(UX.HeaderDpVal)
                                    .fillMaxWidth()
                                    .padding(6.dp),
                                contentAlignment = Alignment.TopEnd
                            ) {
                                var buttonName = ""
                                var buttonIcon: ImageVector = Icons.Default.Archive
                                var clickHandle: () -> Unit = {}

                                when (currentSelection) {
                                    1 -> {
                                        buttonName = "Создать"
                                        buttonIcon = Icons.Default.Addchart
                                        clickHandle = { addTaskAcctivity() }
                                    }

                                    2 -> {
                                        buttonName = "Восстановить все"
                                        buttonIcon = Icons.Default.Archive
                                        clickHandle = { restoreAllArchivedGoals() }
                                    }

                                    3 -> {
                                        buttonName = "Очистить корзину"
                                        buttonIcon = Icons.Default.DeleteForever
                                        clickHandle = { emptyTrash() }
                                    }
                                }

                                UX.LiquidGlassButton(
                                    buttonName,
                                    buttonIcon,
                                    clickHandle
                                )
                            }

                            selection_tasks(currentSelection)
                        }

                        currentSelection == 0 -> {
                            selected_task_foreground_window(
                                onBack = {
                                    currentSelection = currentTaskWindowMode
                                    currentTaskWindow = null
                                }
                            )
                        }
                    }
                }
            }

            if (showAddGoalDialog) {
                AddGoalDialog(
                    onDismiss = {
                        showAddGoalDialog = false
                    }
                )
            }
            DeleteConfirmationDialog()
        }
    }
}

@Composable
fun selection_tasks(mode: Int) {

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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = UX.HeaderDpVal),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(
            items = goals,
            key = { goal -> goal.id }
        ) { goal ->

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
                            Toast.makeText(
                                context,
                                "Перемещено в корзину",
                                Toast.LENGTH_SHORT
                            ).show()
                            goalsRefreshKey++
                        }
                    }

                    openedGoalId = null
                },
                {
                    copyGoal(goal.id)
                    goalsRefreshKey++
                },

                when (mode) {
                    1 -> false
                    else -> true
                },
                onStateChange = { newState ->
                    val updatedGoal = goal.copy(state = newState)

                    saveGoal(updatedGoal, mode)

                    goalsRefreshKey++
                    openedGoalId = null
                }
            )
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

    var isEditing by remember(initialGoal.id) {
        mutableStateOf(false)
    }

    fun updateGoal(updated: Goal) {
        editedGoal = updated

        if (!isEditing) {
            currentTaskWindow = updated
            saveGoal(updated, currentTaskWindowMode)
        }
    }

    val goal = editedGoal
    var stateExpanded by remember { mutableStateOf(false) }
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
                    label = { Text("Название цели") },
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
                        editedGoal = currentTaskWindow ?: initialGoal
                        isEditing = false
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

            TextButton(onClick = onBack) {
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
                value = goal.description,
                onValueChange = {
                    editedGoal = goal.copy(description = it)
                },
                label = { Text("Описание") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )
        } else {
            Text(
                text = goal.description,
                fontSize = 15.sp
            )
        }
        Text(
            text = "Статус",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )

        if (isEditing) {
            Box {
                OutlinedButton(
                    onClick = { stateExpanded = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(stateName)
                    Spacer(Modifier.weight(1f))
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "Выбрать статус"
                    )
                }

                DropdownMenu(
                    expanded = stateExpanded,
                    onDismissRequest = { stateExpanded = false }
                ) {
                    goalStates.forEach { (value, name) ->
                        DropdownMenuItem(
                            text = { Text(name) },
                            onClick = {
                                val updatedGoal = editedGoal.copy(state = value)

                                editedGoal = updatedGoal
                                currentTaskWindow = updatedGoal

                                saveGoal(updatedGoal, currentTaskWindowMode)

                                stateExpanded = false
                                goalsRefreshKey++
                            }
                        )
                    }
                }
            }
        } else {
            Text(
                text = stateName,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Text(
            text = "Срок выполнения",
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold
        )

        GoalDatePicker(
            deadline = goal.deadline,
            onDateSelected = { date ->
                if(LocalDate.now() > date){
                    Toast.makeText(
                        context,
                        "Нельзя выбрать дату в прошлом",
                        Toast.LENGTH_SHORT
                    ).show()
                } else{
                    updateGoal(
                        goal.copy(deadline = date)
                    )
                }
            }
        )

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

        LinearProgressIndicator(
            progress = { goal.progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        )


        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = goal.tasks,
                key = { it.id }
            ) { task ->

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Checkbox(
                            checked = task.completed,
                            onCheckedChange = { checked ->

                                updateGoal(
                                    goal.copy(
                                        tasks = goal.tasks.map {
                                            if (it.id == task.id) {
                                                it.copy(completed = checked)
                                            } else {
                                                it
                                            }
                                        }
                                    )
                                )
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
                                label = { Text("Задача") }
                            )

                            TextButton(
                                onClick = {
                                    editedGoal = editedGoal.copy(
                                        tasks = editedGoal.tasks.filterNot {
                                            it.id == task.id
                                        }
                                    )
                                }
                            ) {
                                Text("✕")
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
                                color = if (task.completed) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }

                    // Срок выполнения конкретной задачи
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 56.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Срок задачи:",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    if (isEditing) {
                        GoalDatePicker(
                            deadline = task.deadline,
                            onDateSelected = { date ->
                                editedGoal = editedGoal.copy(
                                    tasks = editedGoal.tasks.map {
                                        if (it.id == task.id) {
                                            if(LocalDate.now() > date){
                                                Toast.makeText(context,"Нельзя выбрать дату в прошлом",Toast.LENGTH_SHORT).show()
                                                it
                                            }else{
                                                it.copy(deadline = date)
                                            }
                                        } else {
                                            it
                                        }
                                    }
                                )
                            }
                        )
                    } else {
                        Text(
                            text = task.deadline?.toString() ?: "Не установлен",
                            modifier = Modifier.padding(start = 56.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (isEditing) {
            OutlinedButton(
                onClick = {
                    val nextId =
                        (goal.tasks.maxOfOrNull { it.id } ?: 0) + 1

                    editedGoal = goal.copy(
                        tasks = goal.tasks + GoalTask(
                            id = nextId,
                            title = "",
                            completed = false,
                            deadline = null
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth()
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

                    isEditing = false
                },
                enabled = goal.title.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Сохранить изменения")
            }
        }
    }
}
fun addTaskAcctivity() {
    showAddGoalDialog = true
}

@Composable
fun DeleteConfirmationDialog() {
    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = {
                showDeleteConfirmation = false
            },
            title = { Text("Удаление цели") },
            text = {
                Text("Удалить цель без возможности восстановления?")
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteGoalConfirmed(pendingDeleteGoalId, 3)
                    showDeleteConfirmation = false
                    pendingDeleteGoalId = -1
                }) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDeleteConfirmation = false
                    pendingDeleteGoalId = -1
                }) {
                    Text("Отмена")
                }
            }
        )
    }
}
