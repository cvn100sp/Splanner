package com.windows.splanner

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.Airplay
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

@Composable
fun TrustedFolderActivity(onBack: () -> Unit) {
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarScope = rememberCoroutineScope()

    SideEffect {
        appMessage = { message ->
            snackbarScope.launch {
                snackbarHostState.showSnackbar(message)
            }
        }
    }
    DisposableEffect(Unit) {
        onDispose { EncryptedSecureStore.lock() }
    }
    val closeVault = {
        EncryptedSecureStore.lock()
        onBack()
    }
    var refreshKey by remember { mutableStateOf(0) }
    var selectedCategoryId by remember { mutableStateOf<Int?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var selectedEntry by remember { mutableStateOf<SecureGoalEntry?>(null) }
    var categoryName by remember { mutableStateOf("") }

    val categories = remember(refreshKey) { SecureGoalStorage.loadCategories() }
    val entries = remember(refreshKey, selectedCategoryId) {
        SecureGoalStorage.load(selectedCategoryId)
    }
    var reorderedEntries by remember(refreshKey, selectedCategoryId) {
        mutableStateOf(entries)
    }
    val visibleEntries = reorderedEntries.filter { entry ->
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
        val wallpaper = SettingsProvider.wallpaperTheme
        val wallpaperPath = when (wallpaper) {
            2 -> "/drawable/theme_2.jpeg"
            3 -> "/drawable/theme_3.jpeg"
            4 -> "/drawable/theme_4.jpeg"
            else -> "/drawable/theme_1.jpeg"
        }
        val wallpaperBitmap = remember(wallpaper) {
            loadWallpaper(wallpaperPath)
        }
        val wallpaperButtonStyle = UX.appButtonStyle()
        val wallpaperTextColor = UX.rememberWallpaperContentColor(wallpaperBitmap)

        Image(
            bitmap = wallpaperBitmap,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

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
                    wallpaperButtonStyle.contentColor,
                    Icons.Default.ArrowBackIosNew,
                    containerColor = wallpaperButtonStyle.containerColor,
                    onClick = closeVault
                )

                Text(
                    "Защищённая папка",
                    fontSize = 21.sp,
                    color = wallpaperTextColor,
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
                        Icon(Icons.Default.Folder, contentDescription = null, tint = wallpaperTextColor)
                        Text(
                            category.name,
                            modifier = Modifier.weight(1f).padding(start = 10.dp),
                            color = wallpaperTextColor,
                            maxLines = 1
                        )
                        IconButton(
                            modifier = Modifier
                                .shadow(4.dp, CircleShape)
                                .background(wallpaperButtonStyle.containerColor, CircleShape),
                            onClick = {
                                SecureGoalStorage.deleteCategory(category.id)
                                if (selectedCategoryId == category.id) selectedCategoryId = null
                                refreshKey++
                            }
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Удалить категорию",
                                tint = wallpaperButtonStyle.contentColor
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))
		Box(
			modifier = Modifier.padding(12.dp)
		){
	                UX.transparentButtonWithImage(
	                    "Добавить категорию",
	                    wallpaperButtonStyle.contentColor,
	                    Icons.Default.AddCard,
	                    containerColor = wallpaperButtonStyle.containerColor
	                ) {
	                    categoryName = ""
	                    showCategoryDialog = true
	                }
		}
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .padding(horizontal = 18.dp)
            ) {
                if (selectedEntry == null) Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(UX.HeaderDpVal)
                        .padding(vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = wallpaperTextColor)
                    Text(
                        "Защищённые цели",
                        modifier = Modifier.padding(start = 8.dp),
                        fontSize = 19.sp,
                        color = wallpaperTextColor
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
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
                        decorationBox = { inner ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Search, contentDescription = "Поиск", tint = MaterialTheme.colorScheme.onSurface)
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
                            showGoalDialog = true
                        }
                    )
                }

                AnimatedContent(
                    targetState = selectedEntry,
                    transitionSpec = {
                        if (targetState != null) {
                            (
                                slideInHorizontally(
                                    initialOffsetX = { it / 4 },
                                    animationSpec = tween(350)
                                ) + fadeIn(animationSpec = tween(350))
                            ) togetherWith fadeOut(animationSpec = tween(200))
                        } else {
                            (
                                slideInHorizontally(
                                    initialOffsetX = { -it / 4 },
                                    animationSpec = tween(350)
                                ) + fadeIn(animationSpec = tween(350))
                            ) togetherWith (
                                slideOutHorizontally(
                                    targetOffsetX = { it / 4 },
                                    animationSpec = tween(250)
                                ) + fadeOut(animationSpec = tween(250))
                            )
                        }
                    },
                    label = "TrustedGoalScreenAnimation"
                ) { entry ->
                    if (entry != null) {
                        secure_task_foreground_window(
                            initialGoal = entry.goal,
                            categoryId = entry.categoryId,
                            wallpaperTextColor = wallpaperTextColor,
                            onBack = {
                                selectedEntry = null
                                refreshKey++
                            },
                            onSaved = {
                                refreshKey++
                            }
                        )
                    } else if (visibleEntries.isEmpty()) {
                        Box(
                            Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (searchQuery.isBlank())
                                    "В этой категории пока нет целей"
                                else "Ничего не найдено",
                                color = wallpaperTextColor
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
                            itemsIndexed(visibleEntries, key = { _, item -> item.goal.id }) { _, item ->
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
                                    Box(Modifier.weight(1f)) {
                                        UX.GoalCard(
                                            goal = item.goal,
                                            onClick = {
                                                selectedEntry = item
                                            },
                                            onStateChange = { newState ->
                                                if (newState == GoalState.COMPLETED &&
                                                    (item.goal.tasks.isEmpty() ||
                                                        item.goal.tasks.any { !it.completed })
                                                ) {
                                                    showMessage("Не все задачи выполнены!")
                                                } else {
                                                    SecureGoalStorage.save(
                                                        item.goal.copy(state = newState),
                                                        item.categoryId
                                                    )
                                                    refreshKey++
                                                }
                                            }
                                        )
                                    }
                                    val currentIndex = reorderedEntries.indexOfFirst {
                                        it.goal.id == item.goal.id
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        IconButton(
                                            enabled = searchQuery.isBlank() && currentIndex > 0,
                                            modifier = Modifier
                                                .shadow(4.dp, CircleShape)
                                                .background(
                                                    wallpaperButtonStyle.containerColor,
                                                    CircleShape
                                                ),
                                            onClick = {
                                                val updated = reorderedEntries.toMutableList()
                                                val moved = updated.removeAt(currentIndex)
                                                updated.add(currentIndex - 1, moved)
                                                reorderedEntries = updated
                                                SecureGoalStorage.reorder(
                                                    selectedCategoryId,
                                                    updated.map { it.goal.id }
                                                )
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.KeyboardArrowUp,
                                                contentDescription = "Переместить вверх",
                                                tint = wallpaperButtonStyle.contentColor
                                            )
                                        }
                                        IconButton(
                                            enabled = searchQuery.isBlank() &&
                                                currentIndex >= 0 &&
                                                currentIndex < reorderedEntries.lastIndex,
                                            modifier = Modifier
                                                .shadow(4.dp, CircleShape)
                                                .background(
                                                    wallpaperButtonStyle.containerColor,
                                                    CircleShape
                                                ),
                                            onClick = {
                                                val updated = reorderedEntries.toMutableList()
                                                val moved = updated.removeAt(currentIndex)
                                                updated.add(currentIndex + 1, moved)
                                                reorderedEntries = updated
                                                SecureGoalStorage.reorder(
                                                    selectedCategoryId,
                                                    updated.map { it.goal.id }
                                                )
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.KeyboardArrowDown,
                                                contentDescription = "Переместить вниз",
                                                tint = wallpaperButtonStyle.contentColor
                                            )
                                        }
                                        IconButton(
                                            modifier = Modifier
                                                .shadow(4.dp, CircleShape)
                                                .background(wallpaperButtonStyle.containerColor, CircleShape),
                                            onClick = {
                                                SecureGoalStorage.delete(item.goal.id)
                                                refreshKey++
                                            }
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Удалить цель",
                                                tint = wallpaperButtonStyle.contentColor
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

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp)
        )
    }

    if (showGoalDialog) {
        AddGoalDialog(
            dialogTitle = "Новая защищённая цель",
            onDismiss = { showGoalDialog = false },
            onCreate = { draft ->
                val secureGoal = draft.copy(
                    id = SecureGoalStorage.nextGoalId()
                )
                SecureGoalStorage.save(secureGoal, selectedCategoryId)
                refreshKey++
                showMessage("Защищённая цель создана")
            }
        )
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

}
