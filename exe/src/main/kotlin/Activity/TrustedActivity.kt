package com.windows.splanner

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TrustedFolderActivity(onBack: () -> Unit) {
    var refreshKey by remember { mutableStateOf(0) }
    var selectedCategoryId by remember { mutableStateOf<Int?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<SecureGoalEntry?>(null) }
    var categoryName by remember { mutableStateOf("") }
    var goalTitle by remember { mutableStateOf("") }
    var goalDescription by remember { mutableStateOf("") }

    val categories = remember(refreshKey) { SecureGoalStorage.loadCategories() }
    val entries = remember(refreshKey, selectedCategoryId) {
        SecureGoalStorage.load(selectedCategoryId)
    }
    val visibleEntries = entries.filter { entry ->
        val query = searchQuery.trim()
        query.isEmpty() ||
            entry.goal.title.contains(query, ignoreCase = true) ||
            entry.goal.description.contains(query, ignoreCase = true) ||
            entry.goal.tasks.any {
                it.title.contains(query, ignoreCase = true) ||
                    it.description.contains(query, ignoreCase = true)
            }
    }

    Box(Modifier.fillMaxSize()) {
        val wallpaper = SettingsProvider.getProperty("wallpaper")
        val wallpaperPath = when (wallpaper) {
            2 -> "/drawable/theme_2.jpeg"
            3 -> "/drawable/theme_3.jpeg"
            4 -> "/drawable/theme_4.jpeg"
            else -> "/drawable/theme_1.jpeg"
        }
        UX.setWallpaper(wallpaperPath)

        Row(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(UX.MenuDpVal)
                    .background(Color.Transparent),
                horizontalAlignment = Alignment.Start
            ) {
                UX.transparentButtonWithImage(
                    "Назад",
                    Color.Black,
                    Icons.Default.ArrowBackIosNew,
                    onBack
                )

                Text(
                    "Защищённая папка",
                    fontSize = 21.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
                )

                UX.SectionButton(
                    "Без категории",
                    MaterialTheme.colorScheme.primary,
                    selectedCategoryId == null
                ) {
                    selectedCategoryId = null
                }

                categories.forEach { category ->
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .width(UX.MenuDpVal - 12.dp)
                            .height(52.dp)
                            .background(
                                if (selectedCategoryId == category.id)
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                else Color.Transparent,
                                RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
                            )
                            .clickable { selectedCategoryId = category.id }
                            .padding(start = 18.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = null)
                        Text(
                            category.name,
                            modifier = Modifier.weight(1f).padding(start = 10.dp),
                            maxLines = 1
                        )
                        IconButton(onClick = {
                            SecureGoalStorage.deleteCategory(category.id)
                            if (selectedCategoryId == category.id) selectedCategoryId = null
                            refreshKey++
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Удалить категорию")
                        }
                    }
                }

                Spacer(Modifier.weight(1f))
                UX.SectionButton(
                    "Добавить категорию",
                    MaterialTheme.colorScheme.primary,
                    false
                ) {
                    categoryName = ""
                    showCategoryDialog = true
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .padding(horizontal = 18.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(UX.HeaderDpVal)
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null)
                    Text(
                        "Защищённые цели",
                        modifier = Modifier.padding(start = 8.dp),
                        fontSize = 19.sp
                    )
                    Spacer(Modifier.width(18.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .background(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        decorationBox = { inner ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Search, contentDescription = "Поиск")
                                Spacer(Modifier.width(8.dp))
                                Box(Modifier.weight(1f)) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            "Поиск...",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    inner()
                                }
                            }
                        }
                    )
                    Spacer(Modifier.width(12.dp))
                    UX.LiquidGlassButton(
                        "Создать",
                        Icons.Default.Add,
                        onClick = {
                            editingEntry = null
                            goalTitle = ""
                            goalDescription = ""
                            showGoalDialog = true
                        }
                    )
                }

                if (visibleEntries.isEmpty()) {
                    Box(
                        Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (searchQuery.isBlank())
                                "В этой категории пока нет целей"
                            else "Ничего не найдено",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            top = 14.dp,
                            bottom = 20.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(visibleEntries, key = { it.goal.id }) { entry ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) {
                                    UX.GoalCard(
                                        goal = entry.goal,
                                        onClick = {
                                            editingEntry = entry
                                            goalTitle = entry.goal.title
                                            goalDescription = entry.goal.description
                                            showGoalDialog = true
                                        },
                                        onStateChange = { newState ->
                                            if (newState == GoalState.COMPLETED &&
                                                (entry.goal.tasks.isEmpty() ||
                                                    entry.goal.tasks.any { !it.completed })
                                            ) {
                                                showMessage("Не все задачи выполнены!")
                                            } else {
                                                SecureGoalStorage.save(
                                                    entry.goal.copy(state = newState),
                                                    entry.categoryId
                                                )
                                                refreshKey++
                                            }
                                        }
                                    )
                                }
                                IconButton(onClick = {
                                    SecureGoalStorage.delete(entry.goal.id)
                                    refreshKey++
                                }) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Удалить цель"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text("Новая категория") },
            text = {
                OutlinedTextField(
                    value = categoryName,
                    onValueChange = { categoryName = it },
                    label = { Text("Название") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    enabled = categoryName.isNotBlank(),
                    onClick = {
                        try {
                            SecureGoalStorage.createCategory(categoryName)
                            showCategoryDialog = false
                            refreshKey++
                        } catch (_: Exception) {
                            showMessage("Категория с таким названием уже существует")
                        }
                    }
                ) { Text("Создать") }
            },
            dismissButton = {
                TextButton(onClick = { showCategoryDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }

    if (showGoalDialog) {
        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = {
                Text(if (editingEntry == null) "Новая защищённая цель" else "Изменить цель")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = goalTitle,
                        onValueChange = { goalTitle = it },
                        label = { Text("Название цели") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = goalDescription,
                        onValueChange = { goalDescription = it },
                        label = { Text("Описание") },
                        minLines = 2,
                        maxLines = 5
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = goalTitle.isNotBlank(),
                    onClick = {
                        val old = editingEntry
                        val goal = if (old == null) {
                            Goal(
                                id = SecureGoalStorage.nextGoalId(),
                                title = goalTitle.trim(),
                                description = goalDescription.trim()
                            )
                        } else {
                            old.goal.copy(
                                title = goalTitle.trim(),
                                description = goalDescription.trim()
                            )
                        }
                        SecureGoalStorage.save(goal, old?.categoryId ?: selectedCategoryId)
                        showGoalDialog = false
                        refreshKey++
                    }
                ) { Text("Сохранить") }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) {
                    Text("Отмена")
                }
            }
        )
    }
}
